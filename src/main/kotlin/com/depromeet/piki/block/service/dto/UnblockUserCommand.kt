package com.depromeet.piki.block.service.dto

import java.util.UUID

data class UnblockUserCommand(
    val userId: UUID,
    val blockedId: UUID,
)
