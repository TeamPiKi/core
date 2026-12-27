package com.depromeet.piki.folder.service.dto

import com.depromeet.piki.folder.domain.FolderName
import java.util.UUID

data class RenameFolderCommand(
    val userId: UUID,
    val folderId: Long,
    val name: FolderName,
)
