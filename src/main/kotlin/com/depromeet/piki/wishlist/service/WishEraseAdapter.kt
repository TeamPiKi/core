package com.depromeet.piki.wishlist.service

import com.depromeet.piki.user.service.WithdrawnDataErasePort
import com.depromeet.piki.wishlist.repository.WishMemoRepository
import com.depromeet.piki.wishlist.repository.WishRepository
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class WishEraseAdapter(
    private val wishRepository: WishRepository,
    private val wishMemoRepository: WishMemoRepository,
) : WithdrawnDataErasePort {
    // 메모는 위시로만 찾아 위시보다 먼저 지운다
    override fun erase(userId: UUID): Int = wishMemoRepository.hardDeleteAllByUserId(userId) + wishRepository.hardDeleteAllByUserId(userId)
}
