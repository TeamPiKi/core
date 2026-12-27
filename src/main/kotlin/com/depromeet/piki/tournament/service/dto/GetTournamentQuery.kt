package com.depromeet.piki.tournament.service.dto

import java.util.UUID

data class GetTournamentQuery(
    val userId: UUID,
    val tournamentId: Long,
)
