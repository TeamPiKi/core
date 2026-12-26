package com.depromeet.piki.friendship.service

import com.depromeet.piki.friendship.repository.FriendshipRepository
import com.depromeet.piki.user.service.WithdrawnDataErasePort
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class FriendshipEraseAdapter(
    private val friendshipRepository: FriendshipRepository,
) : WithdrawnDataErasePort {
    // 친구 추가는 단방향이라 나를 추가한 행을 남기면 남의 친구 목록에 탈퇴자가 남는다
    override fun erase(userId: UUID): Int = friendshipRepository.hardDeleteAllInvolving(userId)
}
