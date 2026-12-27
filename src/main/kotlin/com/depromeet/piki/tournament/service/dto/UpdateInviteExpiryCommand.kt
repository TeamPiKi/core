package com.depromeet.piki.tournament.service.dto

import java.time.LocalDateTime
import java.util.UUID

data class UpdateInviteExpiryCommand(
    val userId: UUID,
    val tournamentId: Long,
    val newExpiresAt: LocalDateTime,
)
