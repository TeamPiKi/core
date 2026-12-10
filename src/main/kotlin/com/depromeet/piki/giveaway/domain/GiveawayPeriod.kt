package com.depromeet.piki.giveaway.domain

import java.time.Instant

class GiveawayPeriod(
    val closesAt: Instant,
) {
    fun isClosedAt(now: Instant): Boolean = !now.isBefore(closesAt)

    fun requireOpenAt(now: Instant) {
        if (isClosedAt(now)) throw GiveawayException.closed()
    }
}
