package com.depromeet.piki.block.service.dto

import java.util.UUID

data class BlockUserCommand(
    val userId: UUID,
    val blockedId: UUID,
)
