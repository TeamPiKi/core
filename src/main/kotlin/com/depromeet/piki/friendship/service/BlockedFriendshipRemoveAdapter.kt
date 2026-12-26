package com.depromeet.piki.friendship.service

import com.depromeet.piki.block.service.BlockedRelationRemovePort
import com.depromeet.piki.friendship.repository.FriendshipRepository
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class BlockedFriendshipRemoveAdapter(
    private val friendshipRepository: FriendshipRepository,
) : BlockedRelationRemovePort {
    override fun removeBetween(
        userId: UUID,
        blockedId: UUID,
    ) {
        friendshipRepository.delete(userId, blockedId)
        friendshipRepository.delete(blockedId, userId)
    }
}
