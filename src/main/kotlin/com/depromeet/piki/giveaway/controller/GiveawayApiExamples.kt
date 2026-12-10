package com.depromeet.piki.giveaway.controller

import com.depromeet.piki.common.exception.CommonErrorCode
import com.depromeet.piki.common.openapi.OpenApiObjectMapper
import com.depromeet.piki.common.openapi.binds
import com.depromeet.piki.common.openapi.examples
import com.depromeet.piki.common.response.ApiResponseBody
import com.depromeet.piki.common.storage.ImageStorageException
import com.depromeet.piki.giveaway.controller.dto.GiveawayCapturePresignRequest
import com.depromeet.piki.giveaway.controller.dto.GiveawayEntryResponse
import com.depromeet.piki.giveaway.controller.dto.MyGiveawayEntryResponse
import com.depromeet.piki.giveaway.domain.GiveawayException
import com.depromeet.piki.giveaway.service.dto.MyGiveawayEntryResult
import com.depromeet.piki.image.controller.dto.PresignedImageUpload
import com.depromeet.piki.image.domain.ImageUploadException
import com.depromeet.piki.image.domain.ProductImageException
import com.depromeet.piki.user.domain.UserException
import org.springdoc.core.customizers.OperationCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpStatus
import java.time.OffsetDateTime

@Configuration
class GiveawayApiExamples(
    private val openApiObjectMapper: OpenApiObjectMapper,
) {
    @Bean
    fun giveawayOpenApiExamples(): OperationCustomizer =
        OperationCustomizer { operation, handlerMethod ->
            if (handlerMethod.binds(GiveawayController::presignCapture)) {
                operation.examples(openApiObjectMapper.delegate) {
                    add(status = HttpStatus.OK, name = "발급 성공", payload = ApiResponseBody.ok(sampleUpload))
                    add(
                        status = HttpStatus.BAD_REQUEST,
                        name = "contentType 누락",
                        payload =
                            ApiResponseBody.fail<Unit>(
                                CommonErrorCode.INVALID_INPUT,
                                detail = GiveawayCapturePresignRequest.CONTENT_TYPE_REQUIRED_MESSAGE,
                            ),
                    )
                    add(ProductImageException.unsupportedType(), name = "지원하지 않는 이미지 형식")
                    add(ImageUploadException.invalidSize(), name = "contentLength 미지정 또는 0 이하")
                    add(GiveawayException.captureTooLarge(), name = "contentLength 10MB 초과")
                    unauthorized()
                    add(GiveawayException.guestCannotEnter(), name = "게스트")
                    add(UserException.notFound(), name = "유저 없음")
                    add(GiveawayException.alreadyEntered(), name = "이미 응모함")
                    add(GiveawayException.closed(), name = "마감 이후")
                    add(UserException.deletedUser(), name = "탈퇴한 유저")
                    add(ImageStorageException.presignFailed(), name = "업로드 URL 발급 실패")
                }
            }
            if (handlerMethod.binds(GiveawayController::enter)) {
                operation.examples(openApiObjectMapper.delegate) {
                    add(status = HttpStatus.CREATED, name = "응모 완료", payload = ApiResponseBody.created(sampleEntry))
                    add(GiveawayException.invalidInstagramId(), name = "인스타그램 아이디 형식")
                    add(GiveawayException.invalidEmail(), name = "이메일 형식")
                    add(GiveawayException.privacyConsentRequired(), name = "개인정보 수집·이용 동의 안 함")
                    add(ImageUploadException.invalidKey(), name = "발급하지 않은 캡처 key")
                    add(ImageUploadException.notUploaded(), name = "업로드를 마치지 않은 캡처")
                    unauthorized()
                    add(GiveawayException.guestCannotEnter(), name = "게스트")
                    add(UserException.notFound(), name = "유저 없음")
                    add(GiveawayException.alreadyEntered(), name = "이미 응모함")
                    add(GiveawayException.closed(), name = "마감 이후")
                    add(UserException.deletedUser(), name = "탈퇴한 유저")
                    add(ImageStorageException.existsCheckFailed(), name = "업로드 상태 확인 실패")
                }
            }
            if (handlerMethod.binds(GiveawayController::getMyEntry)) {
                operation.examples(openApiObjectMapper.delegate) {
                    add(status = HttpStatus.OK, name = "응모 전", payload = ApiResponseBody.ok(sampleStatus.copy(entered = false)))
                    add(status = HttpStatus.OK, name = "응모함", payload = ApiResponseBody.ok(sampleStatus))
                    unauthorized()
                }
            }
            operation
        }

    companion object {
        private const val SAMPLE_KEY =
            "giveaway-captures/8b3e3d86-8b8b-4e3c-9f2c-3d4e5f607182/550e8400-e29b-41d4-a716-446655440000.jpg"

        private val sampleUpload =
            PresignedImageUpload(
                imageKey = SAMPLE_KEY,
                uploadUrl = "https://piki-images.s3.ap-northeast-2.amazonaws.com/$SAMPLE_KEY?X-Amz-Signature=...",
                contentType = "image/jpeg",
            )

        private val sampleEntry = GiveawayEntryResponse(instagramId = "yebin.day", email = "yebin@piki.day")

        private val sampleStatus =
            MyGiveawayEntryResponse.from(
                MyGiveawayEntryResult(
                    entered = true,
                    closed = false,
                    closesAt = OffsetDateTime.parse("2026-12-25T00:00:00+09:00").toInstant(),
                ),
            )
    }
}
