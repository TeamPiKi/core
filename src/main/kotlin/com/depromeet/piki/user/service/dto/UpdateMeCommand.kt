package com.depromeet.piki.user.service.dto

import java.util.UUID

data class UpdateMeCommand(
    val userId: UUID,
    val nickname: String?,
    val imageKey: String?,
    val isProfilePublic: Boolean? = null,
) {
    fun toUpdateProfileCommand(profileImageUrl: String?): UpdateProfileCommand =
        UpdateProfileCommand(userId = userId, nickname = nickname, profileImageUrl = profileImageUrl, isProfilePublic = isProfilePublic)
}
