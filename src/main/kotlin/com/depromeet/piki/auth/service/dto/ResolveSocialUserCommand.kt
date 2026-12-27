package com.depromeet.piki.auth.service.dto

import com.depromeet.piki.auth.infrastructure.oauth.OAuthUserInfo
import java.util.UUID

data class ResolveSocialUserCommand(
    val userInfo: OAuthUserInfo,
    val currentUserId: UUID?,
)
