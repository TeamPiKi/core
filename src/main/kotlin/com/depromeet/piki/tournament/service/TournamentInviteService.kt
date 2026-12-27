package com.depromeet.piki.tournament.service

import com.depromeet.piki.auth.service.AuthService
import com.depromeet.piki.tournament.service.dto.CompensateGuestJoinCommand
import com.depromeet.piki.tournament.service.dto.JoinTournamentAsGuestCommand
import com.depromeet.piki.tournament.service.dto.JoinTournamentAsGuestResult
import com.depromeet.piki.tournament.service.dto.JoinTournamentCommand
import org.springframework.stereotype.Service

@Service
class TournamentInviteService(
    private val tournamentService: TournamentService,
    private val persistenceService: TournamentSocialPersistenceService,
    private val authService: AuthService,
) {
    fun join(command: JoinTournamentCommand) = tournamentService.join(command)

    fun joinAsGuest(command: JoinTournamentAsGuestCommand): JoinTournamentAsGuestResult {
        val user = persistenceService.createGuestAndJoin(command)
        val tokenPair = try {
            authService.createTokensForUser(user)
        } catch (e: Exception) {
            persistenceService.compensateGuestJoin(CompensateGuestJoinCommand(tournamentId = command.tournamentId, userId = user.id))
            throw e
        }
        return JoinTournamentAsGuestResult(
            tokenPair = tokenPair,
            user = user,
            tournamentId = command.tournamentId,
        )
    }
}
