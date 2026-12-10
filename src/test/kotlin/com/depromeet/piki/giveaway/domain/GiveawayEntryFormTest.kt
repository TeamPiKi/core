package com.depromeet.piki.giveaway.domain

import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith

class GiveawayEntryFormTest {
    @Test
    fun `인스타그램 아이디는 앞의 @ 와 공백을 떼고 소문자로 맞춘다`() {
        assertEquals("yebin.day_01", InstagramHandle.of("  @Yebin.Day_01 ").value)
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = ["", "@", "예빈", "yebin day", "yebin-day", "a234567890123456789012345678901"])
    fun `인스타그램 사용자 이름 규칙을 벗어나면 GIVEAWAY-004 로 거부된다`(raw: String?) {
        val e = assertFailsWith<GiveawayException> { InstagramHandle.of(raw) }

        assertEquals(GiveawayErrorCode.INVALID_INSTAGRAM_ID, e.errorCode)
    }

    @Test
    fun `이메일은 앞뒤 공백만 떼고 그대로 둔다`() {
        assertEquals("Yebin@Piki.day", EntrantEmail.of(" Yebin@Piki.day ").value)
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = ["", "yebin", "yebin@piki", "ye bin@piki.day", "yebin@@piki.day"])
    fun `이메일 형식이 아니면 GIVEAWAY-005 로 거부된다`(raw: String?) {
        val e = assertFailsWith<GiveawayException> { EntrantEmail.of(raw) }

        assertEquals(GiveawayErrorCode.INVALID_EMAIL, e.errorCode)
    }

    @Test
    fun `254자를 넘는 이메일은 거부된다`() {
        val e = assertFailsWith<GiveawayException> { EntrantEmail.of("${"a".repeat(246)}@piki.day") }

        assertEquals(GiveawayErrorCode.INVALID_EMAIL, e.errorCode)
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(booleans = [false])
    fun `개인정보 수집·이용에 동의하지 않으면 GIVEAWAY-006 으로 거부된다`(privacyAgreed: Boolean?) {
        val e = assertFailsWith<GiveawayException> { GiveawayEntryForm.of("yebin.day", "yebin@piki.day", privacyAgreed, true) }

        assertEquals(GiveawayErrorCode.PRIVACY_CONSENT_REQUIRED, e.errorCode)
    }

    @Test
    fun `마케팅 수신 동의를 비우면 동의하지 않은 것으로 본다`() {
        assertFalse(GiveawayEntryForm.of("yebin.day", "yebin@piki.day", true, null).marketingAgreed)
    }
}
