package com.depromeet.piki.folder.repository

import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class PublicFolderCountRepositoryImpl(
    private val publicFolderCountJpaRepository: PublicFolderCountJpaRepository,
) : PublicFolderCountRepository {
    override fun countPublicFolders(userIds: Collection<UUID>): List<UserCountView> =
        publicFolderCountJpaRepository.countPublicFolders(userIds)

    override fun countWishesInPublicFolders(userIds: Collection<UUID>): List<UserCountView> =
        publicFolderCountJpaRepository.countWishesInPublicFolders(userIds)
}
