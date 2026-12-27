package com.depromeet.piki.tournament.service.dto

import java.util.UUID

data class CreatePlayLinkCommand(
    val userId: UUID,
    val tournamentId: Long,
)
