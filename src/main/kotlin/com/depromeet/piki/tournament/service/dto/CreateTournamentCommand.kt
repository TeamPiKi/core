package com.depromeet.piki.tournament.service.dto

import com.depromeet.piki.tournament.service.TOURNAMENT_INVITE_DEFAULT_DURATION_MINUTES
import java.util.UUID

data class CreateTournamentCommand(
    val userId: UUID,
    val name: String,
    val inviteDurationMinutes: Long = TOURNAMENT_INVITE_DEFAULT_DURATION_MINUTES,
)
