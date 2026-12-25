package com.depromeet.piki.notification.fcm.service

import com.depromeet.piki.notification.fcm.repository.UserDeviceRepository
import com.depromeet.piki.user.service.WithdrawnDataEraser
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class UserDeviceEraser(
    private val userDeviceRepository: UserDeviceRepository,
) : WithdrawnDataEraser {
    override fun erase(userId: UUID): Int = userDeviceRepository.deleteAllByUserId(userId)
}
