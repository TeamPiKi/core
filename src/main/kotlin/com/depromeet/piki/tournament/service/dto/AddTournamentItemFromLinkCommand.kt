package com.depromeet.piki.tournament.service.dto

import java.util.UUID

data class AddTournamentItemFromLinkCommand(
    val userId: UUID,
    val tournamentId: Long,
    val url: String,
)
