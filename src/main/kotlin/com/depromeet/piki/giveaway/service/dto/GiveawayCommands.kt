package com.depromeet.piki.giveaway.service.dto

import java.util.UUID

data class PresignGiveawayCaptureCommand(
    val userId: UUID,
    val contentType: String,
    val contentLength: Long?,
)

// 원본 그대로 받는다. 권한·마감을 본 뒤에 서비스가 검증해야 게스트·마감 요청이 입력 오류보다 먼저 걸린다
data class EnterGiveawayCommand(
    val userId: UUID,
    val instagramId: String?,
    val email: String?,
    val captureImageKey: String?,
    val privacyAgreed: Boolean?,
    val marketingAgreed: Boolean?,
)
