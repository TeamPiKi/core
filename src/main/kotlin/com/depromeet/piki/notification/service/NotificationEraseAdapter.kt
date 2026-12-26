package com.depromeet.piki.notification.service

import com.depromeet.piki.notification.repository.NotificationRepository
import com.depromeet.piki.user.service.WithdrawnDataErasePort
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class NotificationEraseAdapter(
    private val notificationRepository: NotificationRepository,
) : WithdrawnDataErasePort {
    override fun erase(userId: UUID): Int = notificationRepository.hardDeleteAllByUserId(userId)
}
