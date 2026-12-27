package com.depromeet.piki.user.service.dto

import java.util.UUID

data class UpdateProfileCommand(
    val userId: UUID,
    val nickname: String?,
    val profileImageUrl: String?,
    val isProfilePublic: Boolean? = null,
)
