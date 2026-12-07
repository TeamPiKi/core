package com.depromeet.piki.product.source

import com.depromeet.piki.product.domain.ProductLink
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import kotlin.test.assertEquals

class SourcePlatformRuleTest {
    @ParameterizedTest
    @CsvSource(
        "pedlar.imweb.me, pedlar",
        "www.pedlar.imweb.me, pedlar",
        "code-graphy.imweb.me, code-graphy",
        "imweb.me, IMWEB",
        "www.imweb.me, IMWEB",
        "m.imweb.me, IMWEB",
    )
    fun `호스팅 도메인의 하위 주소는 등록 도메인 바로 아래 라벨을 쓰고 호스팅사 자신의 주소는 등록한 표시명을 쓴다`(
        host: String,
        expected: String,
    ) {
        val rule = SourcePlatformRule(domain = "imweb.me", displayName = "IMWEB", hosting = true)

        assertEquals(expected, rule.displayNameFor(host))
    }

    @Test
    fun `여러 라벨로 된 호스팅 도메인도 바로 아래 라벨을 가게 이름으로 쓴다`() {
        val rule = SourcePlatformRule(domain = "shop.blogpay.co.kr", displayName = "BLOGPAY", hosting = true)

        assertEquals("declasse", rule.displayNameFor("declasse.shop.blogpay.co.kr"))
    }

    private fun displayName(
        url: String,
        registered: List<SourcePlatformRule>,
        defaults: List<SourcePlatformDefault>,
    ): String? = SourcePlatformRule.displayName(ProductLink.parse(url), SourcePlatformRule.merge(registered, defaults))

    @Test
    fun `같은 도메인은 등록이 기본 목록을 덮고 호스팅 여부도 등록의 것을 따른다`() {
        val defaults = listOf(SourcePlatformDefault("imweb.me", "DEFAULT", hosting = true))
        val registered = listOf(SourcePlatformRule("imweb.me", "REGISTERED", hosting = false))

        assertEquals("pedlar", displayName("https://pedlar.imweb.me/p", emptyList(), defaults))
        assertEquals("REGISTERED", displayName("https://pedlar.imweb.me/p", registered, defaults))
    }

    @Test
    fun `등록과 기본 목록에 부모와 자식 도메인이 갈려 있어도 더 구체적인 도메인이 이긴다`() {
        val parent = SourcePlatformDefault("naver.com", "PARENT", hosting = false)
        val child = SourcePlatformDefault("smartstore.naver.com", "CHILD", hosting = false)

        assertEquals("CHILD", displayName("https://m.smartstore.naver.com/p", listOf(SourcePlatformRule(child.domain, "CHILD", false)), listOf(parent)))
        assertEquals("CHILD", displayName("https://m.smartstore.naver.com/p", listOf(SourcePlatformRule(parent.domain, "PARENT", false)), listOf(child)))
        assertEquals("PARENT", displayName("https://blog.naver.com/p", listOf(SourcePlatformRule(parent.domain, "PARENT", false)), listOf(child)))
    }

    @Test
    fun `등록에도 기본 목록에도 없는 도메인은 결정하지 않는다`() {
        assertEquals(null, displayName("https://unknown.example.com/p", emptyList(), listOf(SourcePlatformDefault("naver.com", "N", false))))
    }

    @Test
    fun `호스팅이 아닌 도메인은 하위 주소에도 등록한 표시명을 쓴다`() {
        val rule = SourcePlatformRule(domain = "29cm.co.kr", displayName = "29CM", hosting = false)

        assertEquals("29CM", rule.displayNameFor("product.29cm.co.kr"))
    }
}
