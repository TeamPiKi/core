package com.depromeet.piki.tournament.service.dto

import java.util.UUID

data class RecordMatchCommand(
    val userId: UUID,
    val tournamentId: Long,
    val currentRound: Int,
    val firstTournamentItemId: Long,
    val secondTournamentItemId: Long,
    val selectedTournamentItemId: Long,
)
