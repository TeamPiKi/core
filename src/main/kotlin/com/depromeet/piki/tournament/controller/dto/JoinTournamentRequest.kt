package com.depromeet.piki.tournament.controller.dto

import com.depromeet.piki.tournament.service.dto.JoinTournamentCommand
import jakarta.validation.constraints.Pattern
import java.util.UUID

data class JoinTournamentRequest(
    @field:Pattern(regexp = "[A-Z]{3}\\d{3}", message = JoinTournamentAsGuestRequest.INVITE_CODE_PATTERN_MESSAGE)
    val inviteCode: String?,
) {
    fun toCommand(
        userId: UUID,
        tournamentId: Long,
    ): JoinTournamentCommand =
        JoinTournamentCommand(userId = userId, tournamentId = tournamentId, inviteCode = inviteCode)
}
