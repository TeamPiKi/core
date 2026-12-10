package com.depromeet.piki.giveaway.domain

import org.junit.jupiter.api.Test
import java.time.OffsetDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GiveawayPeriodTest {
    private val period = GiveawayPeriod(OffsetDateTime.parse("2026-12-25T00:00:00+09:00").toInstant())

    @Test
    fun `12월 24일 23시 59분 59초 KST 까지는 열려 있다`() {
        val lastSecond = OffsetDateTime.parse("2026-12-24T23:59:59+09:00").toInstant()

        assertFalse(period.isClosedAt(lastSecond))
        period.requireOpenAt(lastSecond)
    }

    @Test
    fun `12월 25일 0시 KST 부터 GIVEAWAY-003 으로 거부된다`() {
        val closesAt = OffsetDateTime.parse("2026-12-24T15:00:00Z").toInstant()

        assertTrue(period.isClosedAt(closesAt))
        val e = assertFailsWith<GiveawayException> { period.requireOpenAt(closesAt) }
        assertEquals(GiveawayErrorCode.CLOSED, e.errorCode)
    }
}
