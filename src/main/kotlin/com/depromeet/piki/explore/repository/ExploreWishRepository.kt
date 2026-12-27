package com.depromeet.piki.explore.repository

import com.depromeet.piki.folder.domain.Folder
import com.depromeet.piki.wishlist.domain.Wish
import com.depromeet.piki.wishlist.repository.WishCardView
import java.util.UUID

interface ExploreWishRepository {
    fun findExposedLatest(limit: Int): List<Wish>

    fun findPublicFoldersOf(
        wishId: Long,
        ownerId: UUID,
    ): List<Folder>

    fun findLatestOfOwners(
        ownerIds: Collection<UUID>,
        beforeWishId: Long,
        limit: Int,
    ): List<Wish>

    fun findLatestWishIdByOwner(ownerIds: Collection<UUID>): List<WishCardView>

    fun countLiveByItemId(itemId: Long): Long
}
