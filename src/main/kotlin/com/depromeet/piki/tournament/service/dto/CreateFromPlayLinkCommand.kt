package com.depromeet.piki.tournament.service.dto

import java.util.UUID

data class CreateFromPlayLinkCommand(
    val userId: UUID,
    val sourceTournamentId: Long,
)
