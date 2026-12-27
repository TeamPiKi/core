package com.depromeet.piki.tournament.service.dto

import java.util.UUID

data class AddTournamentItemsFromWishCommand(
    val userId: UUID,
    val tournamentId: Long,
    val itemIds: List<Long>,
)
