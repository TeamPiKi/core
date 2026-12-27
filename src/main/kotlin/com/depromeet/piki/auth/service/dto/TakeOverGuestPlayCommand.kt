package com.depromeet.piki.auth.service.dto

import java.util.UUID

data class TakeOverGuestPlayCommand(
    val guestId: UUID,
    val memberId: UUID,
)
