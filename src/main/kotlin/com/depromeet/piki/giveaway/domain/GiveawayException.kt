package com.depromeet.piki.giveaway.domain

import com.depromeet.piki.common.exception.BaseException
import com.depromeet.piki.common.exception.ErrorCategory
import com.depromeet.piki.common.exception.ErrorCode
import com.depromeet.piki.common.exception.HttpMappable
import org.springframework.http.HttpStatus

class GiveawayException private constructor(
    override val errorCode: ErrorCode,
) : BaseException(errorCode.message),
    HttpMappable {
    override val category: ErrorCategory get() = errorCode.category
    override val httpStatus: HttpStatus get() = errorCode.category.httpStatus

    companion object {
        fun guestCannotEnter(): GiveawayException = GiveawayException(GiveawayErrorCode.GUEST_CANNOT_ENTER)

        fun alreadyEntered(): GiveawayException = GiveawayException(GiveawayErrorCode.ALREADY_ENTERED)

        fun closed(): GiveawayException = GiveawayException(GiveawayErrorCode.CLOSED)

        fun invalidInstagramId(): GiveawayException = GiveawayException(GiveawayErrorCode.INVALID_INSTAGRAM_ID)

        fun invalidEmail(): GiveawayException = GiveawayException(GiveawayErrorCode.INVALID_EMAIL)

        fun privacyConsentRequired(): GiveawayException = GiveawayException(GiveawayErrorCode.PRIVACY_CONSENT_REQUIRED)

        fun captureTooLarge(): GiveawayException = GiveawayException(GiveawayErrorCode.CAPTURE_TOO_LARGE)
    }
}
