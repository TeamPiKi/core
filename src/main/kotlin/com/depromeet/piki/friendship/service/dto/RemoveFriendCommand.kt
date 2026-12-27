package com.depromeet.piki.friendship.service.dto

import java.util.UUID

data class RemoveFriendCommand(
    val userId: UUID,
    val friendId: UUID,
)
