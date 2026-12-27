package com.depromeet.piki.tournament.service.dto

data class StartTournamentResult(
    val tournamentId: Long,
    val items: List<StartTournamentItemResult>,
)
