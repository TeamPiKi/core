package com.depromeet.piki.tournament.service.dto

import java.util.UUID

data class JoinTournamentCommand(
    val userId: UUID,
    val tournamentId: Long,
    val inviteCode: String?,
)
