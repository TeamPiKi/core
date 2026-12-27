package com.depromeet.piki.notification.service.dto

import java.util.UUID

data class GetNotificationHistoryQuery(
    val userId: UUID,
    val rawCursor: String?,
    val rawSize: Int?,
)
