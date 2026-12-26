package com.depromeet.piki.tournament.service

import com.depromeet.piki.auth.service.GuestPlayTakeoverPort
import com.depromeet.piki.tournament.domain.TournamentUser
import com.depromeet.piki.tournament.repository.TournamentItemRepository
import com.depromeet.piki.tournament.repository.TournamentRepository
import com.depromeet.piki.tournament.repository.TournamentUserRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

// 옮기는 것은 tournament_users(참여·진행·완주·참여 닉)와 tournament_items.user_id(담은 사람) 둘뿐이다.
@Component
class GuestPlayTakeoverAdapter(
    private val tournamentRepository: TournamentRepository,
    private val tournamentUserRepository: TournamentUserRepository,
    private val tournamentItemRepository: TournamentItemRepository,
) : GuestPlayTakeoverPort {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional(propagation = Propagation.MANDATORY)
    override fun takeOver(
        guestId: UUID,
        memberId: UUID,
    ) {
        val guestTUs = tournamentUserRepository.findByUserId(guestId)
        if (guestTUs.isEmpty()) return

        // 회원이 이미 자리를 잡은 토너먼트는 건너뛴다 — uk_tournament_users(tournament_id, user_id) 충돌이다.
        // 한 사람이 같은 방에 회원·게스트로 두 번 참여한 비정상 상태라, 회원 행을 정본으로 두고 게스트 행은 접는다.
        // 병합(진행이 앞선 쪽 살리기)은 히스토리 재지향까지 필요해 비용이 이득을 넘는다.
        val occupied = tournamentUserRepository.findTournamentIdsByUserIdIncludingDeleted(memberId).toSet()
        val (conflicting, movableTUs) = guestTUs.partition { it.tournamentId in occupied }

        val movable = movableTUs.map { it.tournamentId }
        val moved = tournamentUserRepository.transferToUser(guestId, memberId, movable)
        // 충돌한 방 전부를 접지는 않는다 — 회원의 활성 참여 행이 있는 방만 접고, 접기 전에 방장 자리도 넘긴다.
        val foldable = foldableConflicts(conflicting, memberId)
        tournamentUserRepository.softDeleteByUserIdAndTournamentIds(guestId, foldable)
        // 아이템은 충돌해 접은 방 것까지 함께 옮겨 합친다. 게스트로 한 "선택"(플레이·히스토리)은 회원 행이 정본이라
        // 버려지지만, 담아 둔 상품은 같은 사람이 담은 것이라 합쳐지는 게 맞다 — 회원 3개 + 게스트 2개면 5개가 된다.
        // 유니크 키가 (tournament_id, item_id)라 같은 상품이 두 번 담길 수 없어 합쳐도 충돌하지 않는다.
        //
        // 접지 않고 남긴 방은 제외한다. 그 방의 참여는 여전히 게스트 것이라, 아이템만 옮기면 그 방에 없는 사람이
        // 상품 주인이 되어 참가자별 개수가 어디에도 안 잡힌다.
        val movedItems = tournamentItemRepository.transferToUser(guestId, memberId, movable + foldable)

        // 계정 생애 이벤트라 정상 흐름도 남긴다(승격 로그와 같은 결). 건너뛴 방이 있으면 함께 드러낸다.
        log.info(
            "게스트 플레이 승계 guestId={} memberId={} 참여이관={} 아이템이관={} 건너뜀={}",
            guestId,
            memberId,
            moved,
            movedItems,
            conflicting.size,
        )
    }

    // 충돌한 방 중 게스트 행을 접어도 되는 토너먼트 id 를 가려낸다. 접기 전에 필요한 방장 자리 인계도 여기서 한다.
    //
    // **접기의 전제는 "회원의 활성 참여 행이 그 방에 있다" 이다.** 충돌 판정은 deletedAt 무관이라(유니크 키에
    // deleted_at 이 없어 삭제된 행도 자리를 점유) 회원이 나간 방도 충돌로 잡힌다. 그 방까지 접으면 회원 행은 삭제된
    // 채로, 살아 있던 게스트 행까지 삭제돼 그 참여가 통째로 사라진다 — 승계가 오히려 데이터를 지우는 셈이다
    // (CodeRabbit). 그래서 활성 회원 행이 없으면 접지 않고 게스트 행을 그대로 남긴다.
    //
    // 남은 게스트 행은 버려진 계정에 묶여 사용자 눈에는 안 보이지만, 지워지지는 않아 나중에 손쓸 여지가 남는다.
    // 삭제된 회원 행을 되살려 병합하는 쪽이 의미상 더 맞을 수 있으나, 히스토리 재지향까지 필요해 이 PR 범위를 넘는다.
    //
    // 방장 인계: 게스트도 토너먼트를 만들 수 있어(회원 전용 게이트가 임시 해제된 상태) 게스트 참여 행이 방장일 수
    // 있다. 방장 판정이 전부 "내 참여 행 id == tournaments.owner_tournament_user_id" 라, 그 행을 접으면 아무도
    // 방장이 아니게 되어 시작·플레이링크·아이템 삭제가 전부 막힌 방이 남는다. FK·트리거가 없어 DB 도 안 잡아준다.
    private fun foldableConflicts(
        conflicting: List<TournamentUser>,
        memberId: UUID,
    ): List<Long> {
        if (conflicting.isEmpty()) return emptyList()
        val activeMemberTUByTournamentId = tournamentUserRepository
            .findByTournamentIds(conflicting.map { it.tournamentId })
            .filter { it.userId == memberId }
            .associateBy { it.tournamentId }
        // 충돌 방은 보통 0~1개라 단건 조회 루프로 둔다 — 배치 조회를 새로 뚫을 만큼의 N 이 아니다.
        return conflicting.mapNotNull { guestTU ->
            val memberTU = activeMemberTUByTournamentId[guestTU.tournamentId]
                ?: run {
                    log.warn(
                        "충돌한 방에 회원 활성 참여 행이 없어 게스트 행을 접지 않는다 tournamentId={} memberId={}",
                        guestTU.tournamentId,
                        memberId,
                    )
                    return@mapNotNull null
                }
            val tournament = tournamentRepository.findTournamentById(guestTU.tournamentId) ?: return@mapNotNull null
            if (tournament.ownerTournamentUserId == guestTU.getId()) {
                tournament.assignOwner(memberTU.getId())
                tournamentRepository.saveTournament(tournament)
                log.info("게스트 방장 자리를 회원에게 넘김 tournamentId={} memberId={}", guestTU.tournamentId, memberId)
            }
            guestTU.tournamentId
        }
    }
}
