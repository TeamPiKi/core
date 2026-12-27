package com.depromeet.piki.tournament.service.dto

import com.depromeet.piki.image.domain.ProductImageKey
import java.util.UUID

data class RegisterTournamentImagesCommand(
    val userId: UUID,
    val tournamentId: Long,
    val imageKeys: List<ProductImageKey>,
)
