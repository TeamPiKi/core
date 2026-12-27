package com.depromeet.piki.notification.fcm.service.dto

import java.util.UUID

data class RegisterDeviceCommand(
    val userId: UUID,
    val deviceId: String,
    val fcmToken: String,
)
