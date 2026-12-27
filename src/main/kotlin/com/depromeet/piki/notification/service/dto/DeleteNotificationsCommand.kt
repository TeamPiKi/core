package com.depromeet.piki.notification.service.dto

import com.depromeet.piki.notification.domain.NotificationSelection
import java.util.UUID

data class DeleteNotificationsCommand(
    val userId: UUID,
    val selection: NotificationSelection,
)
