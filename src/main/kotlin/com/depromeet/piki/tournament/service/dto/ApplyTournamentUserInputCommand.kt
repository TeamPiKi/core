package com.depromeet.piki.tournament.service.dto

import com.depromeet.piki.item.domain.UserInput
import java.util.UUID

data class ApplyTournamentUserInputCommand(
    val userId: UUID,
    val tournamentId: Long,
    val tournamentItemId: Long,
    val userInput: UserInput,
)
