package com.depromeet.piki.tournament.service

import com.depromeet.piki.tournament.domain.Tournament
import com.depromeet.piki.tournament.repository.TournamentHistoryJpaRepository
import com.depromeet.piki.wishlist.service.WishWinnerPort
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Component
class TournamentWinnerAdapter(
    private val tournamentHistoryJpaRepository: TournamentHistoryJpaRepository,
) : WishWinnerPort {
    @Transactional(readOnly = true)
    override fun findWinnerTournamentIdsByItem(
        userId: UUID,
        itemIds: Collection<Long>,
    ): Map<Long, List<Long>> {
        // `IN ()` 은 DB 마다 문법이 갈린다
        if (itemIds.isEmpty()) return emptyMap()
        // 쿼리가 최신 우승 순으로 정렬해 돌려주므로 groupBy 가 그 순서를 그대로 유지한다.
        return tournamentHistoryJpaRepository
            .findWinnerItems(userId, itemIds, Tournament.FINAL_ROUND_SIZE)
            .groupBy({ it.itemId }, { it.tournamentId })
    }
}
