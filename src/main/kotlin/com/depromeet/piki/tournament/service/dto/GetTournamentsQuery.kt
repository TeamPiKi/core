package com.depromeet.piki.tournament.service.dto

import com.depromeet.piki.tournament.domain.TournamentPlayType
import com.depromeet.piki.tournament.domain.TournamentStatus
import java.util.UUID

data class GetTournamentsQuery(
    val userId: UUID,
    val statuses: List<TournamentStatus>?,
    val playType: TournamentPlayType?,
    val ownedOnly: Boolean,
    val limit: Int?,
)
