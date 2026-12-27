package com.depromeet.piki.tournament.controller.dto

import com.depromeet.piki.tournament.service.dto.UpdateInviteExpiryCommand
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Future
import java.time.LocalDateTime
import java.util.UUID

data class UpdateInviteDurationRequest(
    @field:Schema(description = "새 초대 마감 시각 (현재 시각 이후, 최대 24시간 이내)", example = "2026-06-18T15:30:00")
    @field:Future(message = INVITE_EXPIRY_PAST_MESSAGE)
    val newExpiresAt: LocalDateTime,
) {
    fun toCommand(
        userId: UUID,
        tournamentId: Long,
    ): UpdateInviteExpiryCommand =
        UpdateInviteExpiryCommand(userId = userId, tournamentId = tournamentId, newExpiresAt = newExpiresAt)

    companion object {
        const val INVITE_EXPIRY_PAST_MESSAGE = "초대 마감 시각은 현재 시각 이후로 입력해 주세요."
    }
}
