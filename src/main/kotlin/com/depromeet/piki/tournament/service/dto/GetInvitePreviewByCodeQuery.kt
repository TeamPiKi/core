package com.depromeet.piki.tournament.service.dto

import java.util.UUID

data class GetInvitePreviewByCodeQuery(
    val code: String,
    val userId: UUID?,
)
