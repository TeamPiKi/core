package com.depromeet.piki.folder.service.dto

import java.util.UUID

data class ChangeFolderVisibilityCommand(
    val userId: UUID,
    val folderId: Long,
    val isPublic: Boolean,
)
