package com.depromeet.piki.tournament.service.dto

import java.util.UUID

data class GetTournamentItemQuery(
    val userId: UUID,
    val tournamentId: Long,
    val tournamentItemId: Long,
)
