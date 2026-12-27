package com.depromeet.piki.user.service.dto

import java.util.UUID

data class UpdateProfileImageCommand(
    val userId: UUID,
    val profileImageUrl: String,
)
