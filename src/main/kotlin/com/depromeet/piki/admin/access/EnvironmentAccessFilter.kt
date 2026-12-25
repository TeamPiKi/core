package com.depromeet.piki.admin.access

import com.depromeet.piki.admin.config.AdminProperties
import com.depromeet.piki.admin.config.ClientIp
import com.depromeet.piki.common.config.ConditionalOnAdminEnabled
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import org.springframework.web.util.UrlPathHelper

// dev 에서 API 레퍼런스 문서(/docs·/v3/api-docs)와 actuator 만 allowlist IP 게이트로 막는다(#733). prod 는 off.
// 과거엔 도메인 전체를 막았으나, 백엔드 API 는 열어두고(현상유지) "문서 노출 차단"으로 범위를 좁혔다 — dev 문서는
// /docs Discord 커맨드로 grant 받은 IP 만 접근한다. 프로파일이 아니라 env 플래그(admin.environment-gate)로 켠다 —
// 배포가 dev 에만 ENV_ACCESS_GATE=true 를 준다. AdminAccessFilter 와 같은 allowlist·grant 등록 흐름을 공유한다.
//
// 게이트 밖(통과): 백엔드 API·grant 진입(/admin-access/**)·health. grant 받은 IP 와 박스 내부 직결(관측 수집기)은
// 게이트를 통과한다 — "내부 직결" 판정은 ClientIp.isInBoxDirect 가 소유한다(#872).
@Component
@ConditionalOnAdminEnabled
// AccessLogFilter(HIGHEST+3) 바로 안쪽에 둔다(#988) — 같은 값이면 두 필터의 상대 순서가 빈 이름·등록 순서 같은
// 비명세 규칙으로 갈려, 이 게이트가 바깥으로 정렬되는 순간 게이트가 낸 404 가 access log 도 traceId 도 없이 사라진다.
// dev 문서 표면을 훑는 시도가 관측에서 통째로 실명하므로 값을 한 칸 안으로 내려 순서를 확정한다.
@Order(Ordered.HIGHEST_PRECEDENCE + 4)
class EnvironmentAccessFilter(
    private val allowlistService: AdminAllowlistService,
    private val adminProperties: AdminProperties,
) : OncePerRequestFilter() {
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val ip = ClientIp.of(request)
        if (ClientIp.isInBoxDirect(request) || allowlistService.isAllowed(ip)) {
            allowlistService.refresh(ip) // sliding (내부 직결은 키가 없어 no-op)
            filterChain.doFilter(request, response)
            return
        }
        // setStatus 로 막는다(sendError 금지) — sendError 의 /error 디스패치가 메인 체인에서 401 로 바뀌는 걸 피한다.
        response.status = HttpServletResponse.SC_NOT_FOUND
    }

    override fun shouldNotFilter(request: HttpServletRequest): Boolean {
        if (!adminProperties.environmentGate) return true // prod·로컬: 게이트 off
        return !isGatedRequest(request)
    }

    companion object {
        // 게이트 대상 경로 — API 레퍼런스 문서(/docs·/v3/api-docs)와 actuator 만. 나머지(백엔드 API·grant 진입·health)는 통과한다(#733).
        //  - 문서: 전 엔드포인트·스키마의 외부 노출 차단. dev 는 grant 받은 IP 만 접근한다.
        //  - actuator: nginx 403 + 127.0.0.1 바인딩에 더한 앱 레벨 2중 방어(doFilterInternal 의 내부 직결 판정으로 박스 안 Alloy scrape 만 허용).
        private val GATED_ROOTS = listOf("/docs", "/v3/api-docs", "/actuator")

        // 게이트 판정 경로를 Spring 라우팅과 동일하게 정규화한 뒤 매칭한다 — raw requestURI 로 판정하면
        // Spring 은 정규화 경로로 라우팅하는데 판정은 원문이라 불일치가 생겨, `/v3/api-docs;x=1`(matrix param)·
        // `/%64ocs/index.html`(percent-encoding) 처럼 필터는 안 걸고 dispatcher 는 서빙하는 우회가 뚫린다.
        // UrlPathHelper(removeSemicolonContent·urlDecode 기본 on)로 matrix 제거·디코딩해 dispatcher 와 같은 경로를 본다.
        private val PATH_HELPER = UrlPathHelper.defaultInstance

        fun isGatedRequest(request: HttpServletRequest): Boolean = isGatedPath(PATH_HELPER.getPathWithinApplication(request))

        // 세그먼트 경계로 매칭한다 — root 자신, 하위 경로("$root/..."), 확장자 변형("$root.yaml" 등 spec 의 .yaml/.json)만 게이트.
        // startsWith 만 쓰면 /docs-private·/v3/api-docs-extra·/actuatorial 까지 과매칭하므로 경계를 명시한다.
        // "$root." 를 포함하는 이유: springdoc spec 이 /v3/api-docs 와 /v3/api-docs.yaml 양쪽에 서빙돼, 후자를 놓치면 spec 이 샌다.
        fun isGatedPath(uri: String): Boolean =
            GATED_ROOTS.any { uri == it || uri.startsWith("$it/") || uri.startsWith("$it.") }
    }
}
