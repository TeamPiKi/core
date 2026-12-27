package com.depromeet.piki.metrics.dashboard

import java.time.LocalDateTime

data class GetMetricsQuery(
    val from: LocalDateTime,
    val to: LocalDateTime,
    val excludeInternal: Boolean,
)
