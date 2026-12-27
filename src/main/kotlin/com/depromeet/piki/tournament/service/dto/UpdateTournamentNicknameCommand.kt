package com.depromeet.piki.tournament.service.dto

import java.util.UUID

data class UpdateTournamentNicknameCommand(
    val userId: UUID,
    val tournamentId: Long,
    val nickname: String,
)
