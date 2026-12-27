package com.depromeet.piki.tournament.service.dto

import java.util.UUID

data class DeleteTournamentItemCommand(
    val userId: UUID,
    val tournamentId: Long,
    val tournamentItemId: Long,
)
