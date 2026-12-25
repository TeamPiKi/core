package com.depromeet.piki.admin.access

import com.depromeet.piki.admin.config.AdminProperties
import com.depromeet.piki.common.config.ConditionalOnAdminEnabled
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletRequestWrapper
import jakarta.servlet.http.HttpServletResponse
import org.springframework.core.annotation.Order
import org.springframework.http.HttpHeaders
import org.springframework.session.web.http.SessionRepositoryFilter
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import org.springframework.web.util.UrlPathHelper
import java.security.MessageDigest
import java.util.Collections
import java.util.Enumeration

// 봇은 사람 세션이 없고 출발지 IP 가 고정이 아니라 사람용 게이트(AdminAccessFilter)를 쓰지 못한다. 토큰 하나가 신원이다
@Component
@ConditionalOnAdminEnabled
@Order(SessionRepositoryFilter.DEFAULT_ORDER + 2)
class OpsBotAccessFilter(
    private val adminProperties: AdminProperties,
) : OncePerRequestFilter() {
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val expected = adminProperties.opsBotToken
        val presented = request.getHeader(HttpHeaders.AUTHORIZATION)?.takeIf { it.startsWith(BEARER_PREFIX) }?.substring(BEARER_PREFIX.length)
        if (expected.isBlank() || !matches(expected, presented.orEmpty())) {
            // AdminAccessFilter 와 같은 이유로 sendError 를 쓰지 않는다
            response.status = HttpServletResponse.SC_NOT_FOUND
            return
        }
        filterChain.doFilter(WithoutAuthorization(request), response)
    }

    override fun shouldNotFilter(request: HttpServletRequest): Boolean = !PATH_HELPER.getPathWithinApplication(request).startsWith(PATH_PREFIX)

    private fun matches(
        expected: String,
        presented: String,
    ): Boolean = MessageDigest.isEqual(expected.toByteArray(), presented.toByteArray())

    // 뒤의 JWT 필터가 Bearer 값을 사용자 토큰으로 읽어 보고 실패 로그를 남긴다. 봇 토큰이 거기까지 가지 않게 가린다
    private class WithoutAuthorization(
        request: HttpServletRequest,
    ) : HttpServletRequestWrapper(request) {
        override fun getHeader(name: String): String? = if (hidden(name)) null else super.getHeader(name)

        override fun getHeaders(name: String): Enumeration<String> = if (hidden(name)) Collections.emptyEnumeration() else super.getHeaders(name)

        override fun getHeaderNames(): Enumeration<String> = Collections.enumeration(super.getHeaderNames().toList().filterNot(::hidden))

        private fun hidden(name: String): Boolean = name.equals(HttpHeaders.AUTHORIZATION, ignoreCase = true)
    }

    companion object {
        private const val PATH_PREFIX = "/admin-access/ops/"
        private const val BEARER_PREFIX = "Bearer "
        private val PATH_HELPER = UrlPathHelper.defaultInstance
    }
}
