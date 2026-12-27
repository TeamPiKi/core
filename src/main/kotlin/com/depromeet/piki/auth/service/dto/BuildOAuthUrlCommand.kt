package com.depromeet.piki.auth.service.dto

import com.depromeet.piki.auth.infrastructure.oauth.OAuthProvider

data class BuildOAuthUrlCommand(
    val provider: OAuthProvider,
    val redirectUri: String?,
)
