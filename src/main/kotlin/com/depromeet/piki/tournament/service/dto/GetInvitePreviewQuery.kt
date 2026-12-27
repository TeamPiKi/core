package com.depromeet.piki.tournament.service.dto

import java.util.UUID

data class GetInvitePreviewQuery(
    val tournamentId: Long,
    val userId: UUID?,
)
