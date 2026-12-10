package com.depromeet.piki.giveaway.service.dto

import com.depromeet.piki.giveaway.domain.GiveawayCaptureKey
import java.time.Instant

data class GiveawayCaptureUploadResult(
    val imageKey: GiveawayCaptureKey,
    val uploadUrl: String,
    val contentType: String,
)

data class MyGiveawayEntryResult(
    val entered: Boolean,
    val closed: Boolean,
    val closesAt: Instant,
)
