package com.depromeet.piki.admin.access

import com.depromeet.piki.admin.audit.AdminAuditAction
import com.depromeet.piki.admin.audit.AdminAuditService
import com.depromeet.piki.admin.config.AdminProperties
import com.depromeet.piki.admin.config.ClientIp
import com.depromeet.piki.common.config.ConditionalOnAdminEnabled
import io.swagger.v3.oas.annotations.Hidden
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseBody
import org.springframework.web.bind.annotation.RestController
import tools.jackson.databind.ObjectMapper
import java.nio.charset.StandardCharsets

// 백오피스·운영 조회의 유일한 공개 표면 — Discord 슬래시커맨드(인터랙션) + grant 링크. 두 게이트 필터(EnvironmentAccessFilter·
// AdminAccessFilter)는 이 경로(/admin-access/**)를 항상 통과시킨다(여기서 IP 를 등록해야 게이트를 열 수 있으므로).
//
// Slack(HMAC)에서 Discord(Ed25519 인터랙션)로 이관(#654). Discord 앱당 인터랙션 URL 은 1개라, 이 컨트롤러가 공통
// 게이트(서명 검증 → PING → 채널 → allowlist)를 처리한 뒤 data.name 으로 DiscordCommandHandler 에 라우팅한다(#664):
//   piki-admin → AdminGrantCommandHandler (원타임 grant 링크)
//   stats      → StatsCommandHandler (대시보드 지표 조회)
@Hidden
@RestController
@ConditionalOnAdminEnabled
@RequestMapping("/admin-access")
class DiscordAccessController(
    private val verifier: DiscordInteractionVerifier,
    private val allowlistService: AdminAllowlistService,
    private val auditService: AdminAuditService,
    private val adminProperties: AdminProperties,
    private val objectMapper: ObjectMapper,
    handlers: List<DiscordCommandHandler>,
    componentHandlers: List<DiscordComponentHandler>,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val handlersByName: Map<String, DiscordCommandHandler> = handlers.associateBy { it.commandName }
    private val componentsByPrefix: Map<String, DiscordComponentHandler> = componentHandlers.associateBy { it.customIdPrefix }

    init {
        // 커맨드명이 겹치면 associateBy 가 조용히 하나를 덮어써 그 라우팅이 사라진다. 부팅 시점에 깨 fail-fast.
        require(handlers.size == handlersByName.size) {
            "Discord 커맨드명이 중복됐다: ${handlers.map { it.commandName }}"
        }
        require(componentHandlers.size == componentsByPrefix.size) {
            "Discord 버튼 custom_id prefix 가 중복됐다: ${componentHandlers.map { it.customIdPrefix }}"
        }
    }

    // Discord 인터랙션 수신(application/json). Ed25519 서명 검증 후 분기:
    //   PING(type 1)  → PONG (Discord 가 엔드포인트 등록 시 이걸로 살아있음을 확인)
    //   커맨드(type 2) → 채널 게이트 → allowlist 게이트 → data.name 라우팅 → 해당 핸들러 응답(ephemeral)
    @PostMapping("/discord", produces = [MediaType.APPLICATION_JSON_VALUE])
    @ResponseBody
    fun discord(
        request: HttpServletRequest,
        response: HttpServletResponse,
    ): Map<String, Any>? {
        val rawBody = request.inputStream.readBytes().toString(StandardCharsets.UTF_8)
        val valid =
            verifier.verify(
                signatureHex = request.getHeader("X-Signature-Ed25519"),
                timestamp = request.getHeader("X-Signature-Timestamp"),
                rawBody = rawBody,
            )
        if (!valid) {
            // Discord 명세: 서명 무효는 401 이어야 한다. Discord 는 엔드포인트 URL 저장 시 일부러 틀린 서명을 보내
            // 401 이 오는지로 검증기 동작을 확인한다 — 200 을 주면 URL 등록이 거부된다.
            response.status = HttpServletResponse.SC_UNAUTHORIZED
            return null
        }

        val root = objectMapper.readTree(rawBody)
        if ((root.path("type").takeIf { it.canConvertToInt() }?.asInt() ?: 0) == DiscordInteractions.TYPE_PING) {
            return DiscordInteractions.pong()
        }

        // 지정 채널에서만 — 원타임 링크·대화형 조회 등 운영 인터랙션을 정해진 채널로 국한한다(봇이 여러 채널에 있어도).
        // 슬래시커맨드는 admin 채널, 신고 알림 버튼은 신고 채널에서 눌린다(#1291) — 알림이 그 채널에 게시되므로
        // admin 채널만 허용하면 버튼이 늘 거부된다. 어느 쪽도 미설정(blank)이면 fail-closed 로 거부한다
        // (설정 실수로 아무 채널에서나 열리는 것 방지).
        val channelId = DiscordInteractions.channelId(root)
        val allowedChannel =
            DiscordInteractions.isAllowedChannel(
                channelId = channelId,
                interactionType = DiscordInteractions.interactionType(root),
                adminChannelId = adminProperties.discordAdminChannelId,
                reportChannelId = adminProperties.discordReportChannelId,
            )
        if (!allowedChannel) {
            return DiscordInteractions.embed(DiscordInteractions.COLOR_RED, "❌ 사용 불가", "이 채널에서는 사용할 수 없습니다.")
        }

        val userId = DiscordInteractions.userId(root)
        val userName = DiscordInteractions.userName(root)

        // allowlist 게이트 — 허용된 Discord userId 만 통과. 아니면 처리 없이 거부 UI(응답이 ephemeral 이라 본인만 봄).
        if (userId !in adminProperties.discordAdminUserIds) {
            auditService.record(userName, AdminAuditAction.ACCESS_DENIED, "미허용 Discord 계정의 admin 커맨드 시도", ClientIp.of(request))
            return DiscordInteractions.embed(DiscordInteractions.COLOR_RED, "❌ 접근 불가", "이 Discord 계정은 관리자 목록에 없습니다.")
        }

        val interaction = DiscordInteraction(root, userId, userName, ClientIp.of(request))
        // 버튼 클릭(컴포넌트)과 슬래시커맨드는 같은 엔드포인트로 들어온다. 게이트를 통과한 뒤 type 으로 갈린다.
        if (DiscordInteractions.interactionType(root) == DiscordInteractions.TYPE_MESSAGE_COMPONENT) {
            return handleComponent(interaction, DiscordInteractions.customId(root))
        }

        // data.name 라우팅 — 등록되지 않은 커맨드는 거부(운영 실수·미배포 커맨드 방지).
        val commandName = DiscordInteractions.commandName(root)
        val handler =
            handlersByName[commandName]
                ?: return DiscordInteractions.embed(DiscordInteractions.COLOR_RED, "❌ 알 수 없는 명령", "지원하지 않는 명령입니다.")
        // 핸들러 예외(DB 조회 실패 등)가 인터랙션 응답을 통째로 깨지 않게 감싼다.
        // Discord 는 3초 안에 응답이 없으면 사용자에게 "상호작용 실패" 를 띄우므로, 예외도 사용자 대면 embed 로 되돌린다.
        return runCatching { handler.handle(interaction) }
            .getOrElse { e ->
                log.error("Discord 커맨드 처리 실패: command={}", commandName, e)
                DiscordInteractions.embed(DiscordInteractions.COLOR_RED, "❌ 처리 실패", "요청 처리 중 오류가 발생했어요. 잠시 후 다시 시도해주세요.")
            }
    }

    // custom_id = `<prefix>:<인자>`. prefix 로 핸들러를 찾고 인자는 그대로 넘긴다 — 인자 모양은 버튼마다 다르다.
    private fun handleComponent(
        interaction: DiscordInteraction,
        customId: String,
    ): Map<String, Any> {
        val prefix = customId.substringBefore(':')
        val handler =
            componentsByPrefix[prefix]
                ?: return DiscordInteractions.embed(DiscordInteractions.COLOR_RED, "❌ 알 수 없는 버튼", "지원하지 않는 버튼입니다.")
        return runCatching { handler.handle(interaction, customId.substringAfter(':', "")) }
            .getOrElse { e ->
                log.error("Discord 버튼 처리 실패: customId={}", customId, e)
                DiscordInteractions.embed(DiscordInteractions.COLOR_RED, "❌ 처리 실패", "요청 처리 중 오류가 발생했어요. 잠시 후 다시 시도해주세요.")
            }
    }


    // grant 링크 클릭 — 토큰 검증(서명·만료·env·one-time) 후 접속자 IP 를 캡처해 allowlist 등록 후 목적지(dest)로 리다이렉트.
    //   ADMIN → admin 세션 발급(신원·IP 바인딩) + /admin.  DOCS/SPEC(#733) → IP 등록만(세션 없이) + /docs·/v3/api-docs.
    // 토큰은 다른 env 엔드포인트가 발급했을 수 있으나, 이 env 가 서명·env 일치를 확인해 소비한다.
    @GetMapping("/grant")
    fun grant(
        @RequestParam token: String,
        request: HttpServletRequest,
        response: HttpServletResponse,
    ) {
        // 방어적 하드닝(#733): grant 토큰이 URL query 로 오므로 이 응답에서 토큰이 Referer 로 하위요청에 실리거나
        // 캐시·중간 프록시에 남지 않게 막는다. 토큰은 one-time + 3분 TTL 이라 리다이렉트 시점엔 이미 소비됐지만,
        // 소비 이전 유출(브라우저 기록·access log)의 창을 줄이는 심층방어로 둔다.
        response.setHeader("Referrer-Policy", "no-referrer")
        response.setHeader("Cache-Control", "no-store")
        val identity =
            allowlistService.consumeGrantToken(token, adminProperties.environment) ?: run {
                // setStatus 로 끝낸다(sendError 금지) — sendError 는 /error 로 ERROR 디스패치를 일으키고,
                // /error 는 admin 체인 밖이라 메인 JWT 체인이 401 로 가로채 링크가 늘 401 나던 버그가 있었다.
                response.status = HttpServletResponse.SC_NOT_FOUND
                response.contentType = "text/plain;charset=UTF-8"
                response.writer.write("링크가 만료됐거나 이미 사용됐거나 이 환경 링크가 아닙니다. Discord 에서 다시 발급하세요.")
                return
            }
        val ip = ClientIp.of(request)
        allowlistService.grant(ip, identity.name)
        // ADMIN 은 백오피스라 세션(신원)을 발급한다. DOCS/SPEC(#733)는 문서 노출용이라 IP 등록만 하고 세션은 안 준다.
        //
        // 신원을 심기 전에 기존 세션을 버리고 새 id 를 발급한다(#988) — 세션 픽세이션 방어. 그대로 getSession(true)
        // 를 부르면 공격자가 미리 심어둔 JSESSIONID 에 admin 신원이 얹혀, 공격자가 이미 아는 id 가 admin 세션이 된다.
        // Spring Security 의 세션 픽세이션 보호는 인증 이벤트에서 도는데 이 체인은 permitAll(인증 없음)이라 안 돈다.
        // 지금은 아래 IP 바인딩이 피해를 막고 있으나, 같은 egress NAT 를 쓰는 공격자에겐 그 한 겹이 통하지 않는다.
        if (identity.dest.issueSession) {
            request.getSession(false)?.invalidate()
            AdminSession.establish(request.getSession(true), identity.name, ip)
        }
        auditService.record(
            identity.name,
            AdminAuditAction.ACCESS_GRANTED,
            "원타임 링크로 접근 허용(IP 캡처, dest=${identity.dest})",
            ip,
        )
        // 목적지 경로는 enum 이 조립한다 — 대상이 있으면 그 사람의 신고 상세로 직행한다(#1291).
        // 토큰에는 UUID 만 서명돼 있어 임의 경로가 들어올 수 없다.
        response.sendRedirect(identity.dest.pathFor(identity.target))
    }
}
