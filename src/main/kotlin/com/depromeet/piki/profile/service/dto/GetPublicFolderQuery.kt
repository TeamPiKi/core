package com.depromeet.piki.profile.service.dto

import java.util.UUID

data class GetPublicFolderQuery(
    val viewerId: UUID?,
    val ownerId: UUID,
    val folderId: Long,
)
