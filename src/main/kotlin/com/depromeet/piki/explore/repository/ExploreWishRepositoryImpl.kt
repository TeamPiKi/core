package com.depromeet.piki.explore.repository

import com.depromeet.piki.folder.domain.Folder
import com.depromeet.piki.wishlist.domain.Wish
import com.depromeet.piki.wishlist.repository.WishCardView
import org.springframework.data.domain.Limit
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class ExploreWishRepositoryImpl(
    private val exploreWishJpaRepository: ExploreWishJpaRepository,
) : ExploreWishRepository {
    override fun findExposedLatest(limit: Int): List<Wish> = exploreWishJpaRepository.findExposedLatest(limit)

    override fun findPublicFoldersOf(
        wishId: Long,
        ownerId: UUID,
    ): List<Folder> =
        exploreWishJpaRepository.findPublicFoldersOf(wishId, ownerId)

    override fun findLatestOfOwners(
        ownerIds: Collection<UUID>,
        beforeWishId: Long,
        limit: Int,
    ): List<Wish> =
        exploreWishJpaRepository.findLatestOfOwners(ownerIds, beforeWishId, Limit.of(limit))

    override fun findLatestWishIdByOwner(ownerIds: Collection<UUID>): List<WishCardView> =
        exploreWishJpaRepository.findLatestWishIdByOwner(ownerIds)

    override fun countLiveByItemId(itemId: Long): Long = exploreWishJpaRepository.countLiveByItemId(itemId)
}
