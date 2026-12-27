package com.depromeet.piki.tournament.controller.dto

import com.depromeet.piki.tournament.service.dto.RecordMatchCommand
import java.util.UUID

data class RecordMatchRequest(
    val currentRound: Int,
    val firstTournamentItemId: Long,
    val secondTournamentItemId: Long,
    val selectedTournamentItemId: Long,
) {
    fun toCommand(
        userId: UUID,
        tournamentId: Long,
    ): RecordMatchCommand =
        RecordMatchCommand(
            userId = userId,
            tournamentId = tournamentId,
            currentRound = currentRound,
            firstTournamentItemId = firstTournamentItemId,
            secondTournamentItemId = secondTournamentItemId,
            selectedTournamentItemId = selectedTournamentItemId,
        )
}
