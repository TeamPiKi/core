package com.depromeet.piki.tournament.service.dto

data class JoinTournamentAsGuestCommand(
    val tournamentId: Long,
    val inviteCode: String?,
    val nickname: String,
)
