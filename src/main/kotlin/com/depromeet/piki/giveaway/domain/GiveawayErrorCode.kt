package com.depromeet.piki.giveaway.domain

import com.depromeet.piki.common.exception.ErrorCategory
import com.depromeet.piki.common.exception.ErrorCode

// GiveawayException 의 code 배정표(#1370). 번호는 append-only. 이벤트가 끝나 기능을 지우면 prefix GIVEAWAY 는 재사용하지 않는다
enum class GiveawayErrorCode(
    override val code: String,
    override val category: ErrorCategory,
    override val message: String,
) : ErrorCode {
    GUEST_CANNOT_ENTER("GIVEAWAY-001", ErrorCategory.FORBIDDEN, "이벤트는 회원만 참여할 수 있어요."),
    ALREADY_ENTERED("GIVEAWAY-002", ErrorCategory.CONFLICT, "이미 응모했어요."),
    CLOSED("GIVEAWAY-003", ErrorCategory.CONFLICT, "응모가 마감됐어요."),
    INVALID_INSTAGRAM_ID("GIVEAWAY-004", ErrorCategory.INVALID_INPUT, "인스타그램 아이디를 다시 확인해 주세요."),
    INVALID_EMAIL("GIVEAWAY-005", ErrorCategory.INVALID_INPUT, "이메일 주소를 다시 확인해 주세요."),
    PRIVACY_CONSENT_REQUIRED("GIVEAWAY-006", ErrorCategory.INVALID_INPUT, "개인정보 수집·이용에 동의해야 참여할 수 있어요."),
    CAPTURE_TOO_LARGE("GIVEAWAY-007", ErrorCategory.INVALID_INPUT, "캡처 이미지는 10MB 까지 올릴 수 있어요."),
}
