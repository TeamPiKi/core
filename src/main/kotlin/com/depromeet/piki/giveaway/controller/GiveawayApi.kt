package com.depromeet.piki.giveaway.controller

import com.depromeet.piki.common.response.ApiResponseBody
import com.depromeet.piki.giveaway.controller.dto.GiveawayCapturePresignRequest
import com.depromeet.piki.giveaway.controller.dto.GiveawayEntryRequest
import com.depromeet.piki.giveaway.controller.dto.GiveawayEntryResponse
import com.depromeet.piki.giveaway.controller.dto.MyGiveawayEntryResponse
import com.depromeet.piki.image.controller.dto.PresignedImageUpload
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.MediaType
import java.util.UUID

private const val UNAUTHORIZED = "미인증 (JWT 토큰 없음 또는 유효하지 않음)"
private const val GUEST = "권한 없음. 게스트는 응모할 수 없고 앱이 회원 가입으로 보낸다 (GIVEAWAY-001)"
private const val USER_NOT_FOUND = "유저를 찾을 수 없음. JWT 는 유효하지만 DB 에 없다 (USER-001)"
private const val NOT_ELIGIBLE = "응모 불가 (이미 응모함 GIVEAWAY-002 · 마감 이후 GIVEAWAY-003 · 탈퇴한 유저 USER-003)"

@Tag(name = "Giveaway", description = "12월 인스타그램 스토리 이벤트 응모 API")
interface GiveawayApi {
    @Operation(
        summary = "스토리 캡처 업로드 URL 발급",
        description =
            "스토리 캡처를 S3 에 직접 올릴 presigned URL 을 발급한다.\n\n" +
                "- 회원만, 마감 전에, 아직 응모하지 않은 사람만 받을 수 있다.\n" +
                "- 응답의 contentType 헤더로 uploadUrl 에 PUT 한 뒤, imageKey 를 응모 요청에 싣는다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(
                responseCode = "200",
                description = "발급 성공 (uploadUrl · imageKey · contentType)",
                content = [
                    Content(
                        mediaType = MediaType.APPLICATION_JSON_VALUE,
                        schema = Schema(implementation = ApiResponseBody::class),
                    ),
                ],
            ),
            ApiResponse(
                responseCode = "400",
                description =
                    "잘못된 요청 (contentType 누락 COMMON-INVALID-INPUT · 지원하지 않는 이미지 형식 PRODUCTIMAGE-003 · " +
                        "contentLength 미지정 또는 0 이하 UPLOAD-004 · contentLength 10MB 초과 GIVEAWAY-007)",
                content = [
                    Content(
                        mediaType = MediaType.APPLICATION_JSON_VALUE,
                        schema = Schema(implementation = ApiResponseBody::class),
                    ),
                ],
            ),
            ApiResponse(
                responseCode = "401",
                description = UNAUTHORIZED,
                content = [
                    Content(
                        mediaType = MediaType.APPLICATION_JSON_VALUE,
                        schema = Schema(implementation = ApiResponseBody::class),
                    ),
                ],
            ),
            ApiResponse(
                responseCode = "403",
                description = GUEST,
                content = [
                    Content(
                        mediaType = MediaType.APPLICATION_JSON_VALUE,
                        schema = Schema(implementation = ApiResponseBody::class),
                    ),
                ],
            ),
            ApiResponse(
                responseCode = "404",
                description = USER_NOT_FOUND,
                content = [
                    Content(
                        mediaType = MediaType.APPLICATION_JSON_VALUE,
                        schema = Schema(implementation = ApiResponseBody::class),
                    ),
                ],
            ),
            ApiResponse(
                responseCode = "409",
                description = NOT_ELIGIBLE,
                content = [
                    Content(
                        mediaType = MediaType.APPLICATION_JSON_VALUE,
                        schema = Schema(implementation = ApiResponseBody::class),
                    ),
                ],
            ),
            ApiResponse(
                responseCode = "502",
                description = "외부 의존성 실패. 업로드 URL 발급 실패라 재시도할 수 있다 (STORAGE-002)",
                content = [
                    Content(
                        mediaType = MediaType.APPLICATION_JSON_VALUE,
                        schema = Schema(implementation = ApiResponseBody::class),
                    ),
                ],
            ),
        ],
    )
    fun presignCapture(
        @Parameter(hidden = true) userId: UUID,
        request: GiveawayCapturePresignRequest,
    ): ApiResponseBody<PresignedImageUpload>

    @Operation(
        summary = "이벤트 응모",
        description =
            "인스타그램 아이디·이메일·스토리 캡처로 응모한다.\n\n" +
                "- 회원만, 마감 전에, 한 사람당 한 번 응모할 수 있다.\n" +
                "- 개인정보 수집·이용 동의(privacyAgreed)는 true 여야 한다. 마케팅 수신 동의는 선택이다.\n" +
                "- 캡처는 업로드 URL 발급으로 받은 imageKey 에 업로드를 마친 뒤 보낸다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(
                responseCode = "201",
                description = "응모 완료",
                content = [
                    Content(
                        mediaType = MediaType.APPLICATION_JSON_VALUE,
                        schema = Schema(implementation = ApiResponseBody::class),
                    ),
                ],
            ),
            ApiResponse(
                responseCode = "400",
                description =
                    "잘못된 요청 (인스타그램 아이디 형식 GIVEAWAY-004 · 이메일 형식 GIVEAWAY-005 · " +
                        "개인정보 수집·이용 동의 안 함 GIVEAWAY-006 · 발급하지 않은 캡처 key UPLOAD-001 · " +
                        "업로드를 마치지 않은 캡처 UPLOAD-002)",
                content = [
                    Content(
                        mediaType = MediaType.APPLICATION_JSON_VALUE,
                        schema = Schema(implementation = ApiResponseBody::class),
                    ),
                ],
            ),
            ApiResponse(
                responseCode = "401",
                description = UNAUTHORIZED,
                content = [
                    Content(
                        mediaType = MediaType.APPLICATION_JSON_VALUE,
                        schema = Schema(implementation = ApiResponseBody::class),
                    ),
                ],
            ),
            ApiResponse(
                responseCode = "403",
                description = GUEST,
                content = [
                    Content(
                        mediaType = MediaType.APPLICATION_JSON_VALUE,
                        schema = Schema(implementation = ApiResponseBody::class),
                    ),
                ],
            ),
            ApiResponse(
                responseCode = "404",
                description = USER_NOT_FOUND,
                content = [
                    Content(
                        mediaType = MediaType.APPLICATION_JSON_VALUE,
                        schema = Schema(implementation = ApiResponseBody::class),
                    ),
                ],
            ),
            ApiResponse(
                responseCode = "409",
                description = NOT_ELIGIBLE,
                content = [
                    Content(
                        mediaType = MediaType.APPLICATION_JSON_VALUE,
                        schema = Schema(implementation = ApiResponseBody::class),
                    ),
                ],
            ),
            ApiResponse(
                responseCode = "502",
                description = "외부 의존성 실패. 업로드 상태 확인 실패라 재시도할 수 있다 (STORAGE-003)",
                content = [
                    Content(
                        mediaType = MediaType.APPLICATION_JSON_VALUE,
                        schema = Schema(implementation = ApiResponseBody::class),
                    ),
                ],
            ),
        ],
    )
    fun enter(
        @Parameter(hidden = true) userId: UUID,
        request: GiveawayEntryRequest,
    ): ApiResponseBody<GiveawayEntryResponse>

    @Operation(
        summary = "내 응모 상태",
        description =
            "응모했는지와 마감됐는지를 돌려준다. 결과 화면의 이벤트 배너 상태를 정하는 데 쓴다.\n\n" +
                "- 게스트도 호출할 수 있고, 게스트는 늘 entered=false 다.",
    )
    @ApiResponses(
        value = [
            ApiResponse(
                responseCode = "200",
                description = "조회 성공",
                content = [
                    Content(
                        mediaType = MediaType.APPLICATION_JSON_VALUE,
                        schema = Schema(implementation = ApiResponseBody::class),
                    ),
                ],
            ),
            ApiResponse(
                responseCode = "401",
                description = UNAUTHORIZED,
                content = [
                    Content(
                        mediaType = MediaType.APPLICATION_JSON_VALUE,
                        schema = Schema(implementation = ApiResponseBody::class),
                    ),
                ],
            ),
        ],
    )
    fun getMyEntry(
        @Parameter(hidden = true) userId: UUID,
    ): ApiResponseBody<MyGiveawayEntryResponse>
}
