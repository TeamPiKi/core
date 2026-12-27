package com.depromeet.piki.user.service.dto

import java.util.UUID

data class PresignProfileImageCommand(
    val userId: UUID,
    val contentType: String,
    val contentLength: Long?,
)
