package com.depromeet.piki.profile.service.dto

import java.util.UUID

data class GetProfileQuery(
    val viewerId: UUID?,
    val ownerId: UUID,
)
