package com.depromeet.piki.metrics.dashboard

import java.time.LocalDateTime

data class ResolveMetricsRangeQuery(
    val preset: String?,
    val from: LocalDateTime?,
    val to: LocalDateTime?,
)
