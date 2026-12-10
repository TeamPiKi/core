package com.depromeet.piki.giveaway.controller.dto

import com.depromeet.piki.giveaway.domain.GiveawayEntry
import com.depromeet.piki.giveaway.service.dto.MyGiveawayEntryResult
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDateTime
import java.time.ZoneOffset

@Schema(description = "응모 결과")
data class GiveawayEntryResponse(
    @field:Schema(description = "저장된 인스타그램 아이디 (@ 없이 소문자)", example = "yebin.day")
    val instagramId: String,
    @field:Schema(description = "당첨 안내를 받을 이메일", example = "yebin@piki.day")
    val email: String,
) {
    companion object {
        fun from(entry: GiveawayEntry): GiveawayEntryResponse = GiveawayEntryResponse(instagramId = entry.instagramId, email = entry.email)
    }
}

@Schema(description = "내 응모 상태")
data class MyGiveawayEntryResponse(
    @field:Schema(description = "응모했으면 true", example = "false")
    val entered: Boolean,
    @field:Schema(description = "마감됐으면 true", example = "false")
    val closed: Boolean,
    @field:Schema(description = "이 시각부터 응모를 받지 않는다", example = "2026-12-25T00:00:00+09:00")
    val closesAt: LocalDateTime,
) {
    companion object {
        // 전역 직렬화기가 UTC LocalDateTime 을 +09:00 으로 내린다(JacksonConfig)
        fun from(result: MyGiveawayEntryResult): MyGiveawayEntryResponse =
            MyGiveawayEntryResponse(
                entered = result.entered,
                closed = result.closed,
                closesAt = LocalDateTime.ofInstant(result.closesAt, ZoneOffset.UTC),
            )
    }
}
