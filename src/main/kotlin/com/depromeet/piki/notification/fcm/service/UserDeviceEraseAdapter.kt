package com.depromeet.piki.notification.fcm.service

import com.depromeet.piki.notification.fcm.repository.UserDeviceRepository
import com.depromeet.piki.user.service.WithdrawnDataErasePort
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class UserDeviceEraseAdapter(
    private val userDeviceRepository: UserDeviceRepository,
) : WithdrawnDataErasePort {
    override fun erase(userId: UUID): Int = userDeviceRepository.deleteAllByUserId(userId)
}
