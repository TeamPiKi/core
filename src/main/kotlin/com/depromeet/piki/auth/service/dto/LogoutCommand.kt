package com.depromeet.piki.auth.service.dto

import java.util.UUID

data class LogoutCommand(
    val userId: UUID,
    val refreshToken: String?,
    val deviceId: String?,
)
