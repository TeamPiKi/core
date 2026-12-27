package com.depromeet.piki.tournament.service.dto

import com.depromeet.piki.product.domain.ProductLink
import java.util.UUID

data class RegisterTournamentLinkCommand(
    val userId: UUID,
    val tournamentId: Long,
    val link: ProductLink,
)
