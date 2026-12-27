package com.depromeet.piki.image.service.dto

import com.depromeet.piki.image.domain.UploadSize
import java.util.UUID

data class PresignProfileUploadCommand(
    val userId: UUID,
    val extension: String,
    val contentType: String,
    val size: UploadSize,
)
