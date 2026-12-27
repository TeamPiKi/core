package com.depromeet.piki.tournament.service

import com.depromeet.piki.tournament.domain.TournamentException
import com.depromeet.piki.tournament.domain.TournamentUser
import com.depromeet.piki.tournament.event.TournamentJoined
import com.depromeet.piki.tournament.repository.TournamentRepository
import com.depromeet.piki.tournament.repository.TournamentUserRepository
import com.depromeet.piki.tournament.service.dto.CompensateGuestJoinCommand
import com.depromeet.piki.tournament.service.dto.JoinTournamentAsGuestCommand
import com.depromeet.piki.user.domain.User
import com.depromeet.piki.user.domain.UserException
import com.depromeet.piki.user.service.UserService
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

// 게스트 유저 생성과 토너먼트 참여를 하나의 트랜잭션으로 묶는다.
// TournamentInviteService 의 joinAsGuest 는 JWT 발급(외부 호출)을 트랜잭션 밖에서 해야 하므로,
// 영속화만 이 빈에 위임한다.
@Service
class TournamentSocialPersistenceService(
    private val tournamentRepository: TournamentRepository,
    private val tournamentUserRepository: TournamentUserRepository,
    private val userService: UserService,
    private val eventPublisher: ApplicationEventPublisher,
) {
    @Transactional
    fun createGuestAndJoin(command: JoinTournamentAsGuestCommand): User {
        val tournament =
            tournamentRepository.findTournamentByIdForUpdate(command.tournamentId)
                ?: throw TournamentException.notFoundTournament()
        tournament.checkJoinable(command.inviteCode)
        if (tournamentUserRepository.countByTournamentId(command.tournamentId) >= TOURNAMENT_MAX_PARTICIPANT_COUNT) {
            throw TournamentException.participantLimitExceeded()
        }
        // 게스트 참여 닉은 그 토너먼트 안에서만 유일하다(#1287). 프로필 닉네임 풀과는 겹쳐도 된다.
        // 신규 게스트라 제외할 자기 자신은 없다.
        if (tournamentUserRepository.existsNicknameInTournament(command.tournamentId, command.nickname)) {
            throw UserException.duplicateNickname()
        }
        val user = userService.createGuestWithNickname(command.nickname)
        // 토너먼트 닉네임을 게스트의 프로필 닉네임(방금 입력값)으로 채운다(#1018) — 이후 수정은 프로필과 분리.
        tournamentUserRepository.save(TournamentUser(command.tournamentId, user.id, user.nickname))
        // 게스트 합류도 일반 참여와 같은 사실이라 같은 이벤트를 발행한다. 커밋된 뒤에만 전달되도록 트랜잭션 안에서 (롤백 시 미발행).
        eventPublisher.publishEvent(TournamentJoined(tournamentId = command.tournamentId, actorId = user.id))
        return user
    }

    @Transactional
    fun compensateGuestJoin(command: CompensateGuestJoinCommand) {
        tournamentUserRepository.softDeleteByTournamentIdAndUserId(command.tournamentId, command.userId)
        userService.softDelete(command.userId)
    }
}
