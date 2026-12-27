package com.depromeet.piki.folder.service.dto

import com.depromeet.piki.folder.domain.FolderWishSelection
import java.util.UUID

data class MoveFolderWishesCommand(
    val userId: UUID,
    val folderId: Long,
    val targetFolderId: Long,
    val selection: FolderWishSelection,
)
