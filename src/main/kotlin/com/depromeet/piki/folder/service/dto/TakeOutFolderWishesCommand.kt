package com.depromeet.piki.folder.service.dto

import com.depromeet.piki.folder.domain.FolderWishSelection
import java.util.UUID

data class TakeOutFolderWishesCommand(
    val userId: UUID,
    val folderId: Long,
    val selection: FolderWishSelection,
)
