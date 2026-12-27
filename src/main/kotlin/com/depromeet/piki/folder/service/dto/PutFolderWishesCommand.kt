package com.depromeet.piki.folder.service.dto

import com.depromeet.piki.folder.domain.FolderWishIds
import java.util.UUID

data class PutFolderWishesCommand(
    val userId: UUID,
    val folderId: Long,
    val wishIds: FolderWishIds,
)
