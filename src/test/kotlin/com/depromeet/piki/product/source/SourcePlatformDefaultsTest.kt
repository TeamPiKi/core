package com.depromeet.piki.product.source

import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SourcePlatformDefaultsTest {
    @Test
    fun `저장소의 기본 목록 파일은 형식 검사를 통과한다`() {
        assertTrue(SourcePlatformDefaults.all.isNotEmpty())
    }

    @Test
    fun `주석과 빈 줄을 건너뛰고 셋째 칸으로 호스팅 여부를 읽는다`() {
        val defaults = SourcePlatformDefaults.parse(listOf("# 설명", "", "29cm.co.kr, 29CM", "imweb.me,아임웹,hosting"))

        assertEquals(
            listOf(SourcePlatformDefault("29cm.co.kr", "29CM", hosting = false), SourcePlatformDefault("imweb.me", "아임웹", hosting = true)),
            defaults,
        )
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "29cm.co.kr",
            "29cm.co.kr,29CM,host",
            "29cm.co.kr,29CM,hosting,extra",
            "29CM.co.kr,29CM",
            "localhost,로컬",
            "https://29cm.co.kr,29CM",
            "29cm.co.kr/,29CM",
            "29cm .co.kr,29CM",
            "\uFEFF29cm.co.kr,29CM",
            "29cm.co.kr,",
        ],
    )
    fun `형식이 어긋난 줄은 기동 전에 거절한다`(line: String) {
        assertFailsWith<IllegalArgumentException> { SourcePlatformDefaults.parse(listOf(line)) }
    }

    @Test
    fun `같은 도메인을 두 번 적으면 거절한다`() {
        assertFailsWith<IllegalArgumentException> { SourcePlatformDefaults.parse(listOf("29cm.co.kr,29CM", "29cm.co.kr,이구")) }
    }
}
