package com.depromeet.piki.notification.fcm.service

import com.depromeet.piki.auth.service.LogoutCleanupPort
import com.depromeet.piki.notification.fcm.service.dto.UnregisterDeviceCommand
import org.springframework.stereotype.Component
import java.util.UUID

// 안 끊으면 로그아웃한 기기에 그 계정의 알림이 계속 뜨고, 발송 payload 가 표시 블록이라 앱이 거를 수도 없다(#922)
@Component
class LoggedOutDeviceCleanupAdapter(
    private val userDeviceService: UserDeviceService,
) : LogoutCleanupPort {
    override fun cleanUp(
        userId: UUID,
        deviceId: String,
    ) = userDeviceService.unregister(UnregisterDeviceCommand(userId = userId, deviceId = deviceId))
}
