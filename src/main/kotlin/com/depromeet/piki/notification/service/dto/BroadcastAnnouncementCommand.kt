package com.depromeet.piki.notification.service.dto

import com.depromeet.piki.notification.domain.Notification
import com.depromeet.piki.notification.domain.NotificationType
import java.util.UUID

data class BroadcastAnnouncementCommand(
    val pushTitle: String,
    val pushBody: String,
    val pushEnabled: Boolean,
    val refId: Long,
    val recipients: List<UUID>,
) {
    fun toNotification(recipient: UUID): Notification = Notification(recipient, NotificationType.ANNOUNCEMENT, pushTitle, pushBody, refId)
}
