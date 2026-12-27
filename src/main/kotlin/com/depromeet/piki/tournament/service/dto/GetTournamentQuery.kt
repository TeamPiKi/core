package com.depromeet.piki.tournament.service.dto

import java.util.UUID

data class GetTournamentQuery(
    val tournamentId: Long,
    val userId: UUID,
)
