package com.depromeet.piki.tournament.service.dto

import java.util.UUID

data class CompensateGuestJoinCommand(
    val tournamentId: Long,
    val userId: UUID,
)
