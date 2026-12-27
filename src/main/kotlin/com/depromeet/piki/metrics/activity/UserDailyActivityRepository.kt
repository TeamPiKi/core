package com.depromeet.piki.metrics.activity

import java.time.LocalDate
import java.util.UUID

interface UserDailyActivityRepository {
    fun recordActive(
        userId: UUID,
        activeDate: LocalDate,
    )
}
