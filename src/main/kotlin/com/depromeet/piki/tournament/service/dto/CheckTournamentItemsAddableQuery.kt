package com.depromeet.piki.tournament.service.dto

import java.util.UUID

data class CheckTournamentItemsAddableQuery(
    val userId: UUID,
    val tournamentId: Long,
)
