package com.depromeet.piki.notification.fcm.service.dto

import java.util.UUID

data class UnregisterDeviceCommand(
    val userId: UUID,
    val deviceId: String,
)
