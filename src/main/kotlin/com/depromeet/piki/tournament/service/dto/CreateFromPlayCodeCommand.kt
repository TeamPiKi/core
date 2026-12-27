package com.depromeet.piki.tournament.service.dto

import java.util.UUID

data class CreateFromPlayCodeCommand(
    val userId: UUID,
    val code: String,
)
