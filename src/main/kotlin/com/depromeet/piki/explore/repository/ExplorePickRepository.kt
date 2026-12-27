package com.depromeet.piki.explore.repository

import com.depromeet.piki.tournament.domain.TournamentItem
import com.depromeet.piki.user.domain.IdentityType

interface ExplorePickRepository {
    fun findExposedLatest(
        finalRound: Int,
        member: IdentityType,
        limit: Int,
    ): List<ExplorePickRow>

    fun findPick(
        pickId: Long,
        finalRound: Int,
    ): ExplorePickRow?

    fun findCandidates(tournamentId: Long): List<TournamentItem>
}
