package com.depromeet.piki.giveaway.controller.dto

import com.depromeet.piki.giveaway.service.dto.EnterGiveawayCommand
import com.depromeet.piki.giveaway.service.dto.PresignGiveawayCaptureCommand
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import java.util.UUID

@Schema(description = "스토리 캡처 업로드 URL 발급 요청")
data class GiveawayCapturePresignRequest(
    @field:NotBlank(message = CONTENT_TYPE_REQUIRED_MESSAGE)
    @field:Schema(
        description = "올릴 이미지의 MIME 타입 (png · jpeg · webp · heic · heif)",
        example = "image/png",
    )
    val contentType: String,
    @field:Schema(
        description = "이미지 파일의 바이트 수 (1 이상 10MB 이하). 서명에 묶여 PUT 시 Content-Length 와 같아야 한다.",
        example = "2516582",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val contentLength: Long?,
) {
    fun toCommand(userId: UUID): PresignGiveawayCaptureCommand = PresignGiveawayCaptureCommand(userId, contentType, contentLength)

    companion object {
        const val CONTENT_TYPE_REQUIRED_MESSAGE = "이미지 형식을 입력해 주세요."
    }
}

// 필드 검증은 Bean Validation 이 아니라 도메인이 한다. 필드마다 code 가 달라야 클라가 어느 입력이 틀렸는지 가른다
@Schema(description = "이벤트 응모 요청")
data class GiveawayEntryRequest(
    @field:Schema(description = "인스타그램 아이디. 앞의 @ 는 있어도 되고, 소문자로 맞춰 저장한다", example = "@yebin.day")
    val instagramId: String?,
    @field:Schema(description = "당첨 안내를 받을 이메일", example = "yebin@piki.day")
    val email: String?,
    @field:Schema(
        description = "캡처 업로드 URL 발급 응답의 imageKey. 업로드를 마친 뒤 보낸다",
        example = "giveaway-captures/8b3e3d86-8b8b-4e3c-9f2c-3d4e5f607182/550e8400-e29b-41d4-a716-446655440000.jpg",
    )
    val captureImageKey: String?,
    @field:Schema(description = "[필수] 개인정보 수집·이용 동의. true 가 아니면 400", example = "true")
    val privacyAgreed: Boolean?,
    @field:Schema(description = "[선택] 마케팅 정보 수신 동의. 비우면 false", example = "false")
    val marketingAgreed: Boolean?,
) {
    fun toCommand(userId: UUID): EnterGiveawayCommand =
        EnterGiveawayCommand(
            userId = userId,
            instagramId = instagramId,
            email = email,
            captureImageKey = captureImageKey,
            privacyAgreed = privacyAgreed,
            marketingAgreed = marketingAgreed,
        )
}
