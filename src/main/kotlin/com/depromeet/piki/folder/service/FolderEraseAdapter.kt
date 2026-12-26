package com.depromeet.piki.folder.service

import com.depromeet.piki.folder.repository.FolderRepository
import com.depromeet.piki.folder.repository.FolderWishRepository
import com.depromeet.piki.user.service.WithdrawnDataErasePort
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class FolderEraseAdapter(
    private val folderRepository: FolderRepository,
    private val folderWishRepository: FolderWishRepository,
) : WithdrawnDataErasePort {
    // 연결은 폴더로만 찾아 폴더보다 먼저 지운다
    override fun erase(userId: UUID): Int =
        folderWishRepository.hardDeleteAllByUserId(userId) + folderRepository.hardDeleteAllByUserId(userId)
}
