package com.depromeet.piki.auth.service.dto

import java.util.UUID

data class UpdateSocialEmailCommand(
    val userId: UUID,
    val email: String?,
)
