package com.depromeet.piki.folder.repository

import java.util.UUID

interface PublicFolderCountRepository {
    fun countPublicFolders(userIds: Collection<UUID>): List<UserCountView>

    fun countWishesInPublicFolders(userIds: Collection<UUID>): List<UserCountView>
}
