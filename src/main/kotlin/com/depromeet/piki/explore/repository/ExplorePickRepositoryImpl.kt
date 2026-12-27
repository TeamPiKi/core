package com.depromeet.piki.explore.repository

import com.depromeet.piki.tournament.domain.TournamentItem
import com.depromeet.piki.user.domain.IdentityType
import org.springframework.data.domain.Limit
import org.springframework.stereotype.Repository

@Repository
class ExplorePickRepositoryImpl(
    private val explorePickJpaRepository: ExplorePickJpaRepository,
) : ExplorePickRepository {
    override fun findExposedLatest(
        finalRound: Int,
        member: IdentityType,
        limit: Int,
    ): List<ExplorePickRow> =
        explorePickJpaRepository.findExposedLatest(finalRound, member, Limit.of(limit))

    override fun findPick(
        pickId: Long,
        finalRound: Int,
    ): ExplorePickRow? =
        explorePickJpaRepository.findPick(pickId, finalRound)

    override fun findCandidates(tournamentId: Long): List<TournamentItem> = explorePickJpaRepository.findCandidates(tournamentId)
}
