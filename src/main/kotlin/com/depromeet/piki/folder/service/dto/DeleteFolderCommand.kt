package com.depromeet.piki.folder.service.dto

import java.util.UUID

data class DeleteFolderCommand(
    val userId: UUID,
    val folderId: Long,
)
