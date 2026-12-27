package com.depromeet.piki.folder.service.dto

import com.depromeet.piki.folder.domain.FolderName
import java.util.UUID

data class CreateFolderCommand(
    val userId: UUID,
    val name: FolderName,
)
