package com.depromeet.piki.product.source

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

    @Test
    fun `호스팅이 아닌 도메인은 하위 주소에도 등록한 표시명을 쓴다`() {
        val rule = SourcePlatformRule(domain = "29cm.co.kr", displayName = "29CM", hosting = false)

        assertEquals("29CM", rule.displayNameFor("product.29cm.co.kr"))
    }
}
