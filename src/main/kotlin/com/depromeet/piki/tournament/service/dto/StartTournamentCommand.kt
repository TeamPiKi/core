package com.depromeet.piki.tournament.service.dto

import java.util.UUID

data class StartTournamentCommand(
    val userId: UUID,
    val tournamentId: Long,
)
