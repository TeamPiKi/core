package com.depromeet.piki.notification.service

import com.depromeet.piki.notification.repository.NotificationRepository
import com.depromeet.piki.user.service.WithdrawnDataEraser
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class NotificationEraser(
    private val notificationRepository: NotificationRepository,
) : WithdrawnDataEraser {
    override fun erase(userId: UUID): Int = notificationRepository.hardDeleteAllByUserId(userId)
}
