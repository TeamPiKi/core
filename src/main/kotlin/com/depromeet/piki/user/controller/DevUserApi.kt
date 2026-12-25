package com.depromeet.piki.user.controller

import com.depromeet.piki.common.response.ApiResponseBody
import com.depromeet.piki.user.controller.dto.DevUserSummaryResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.media.Content
import io.swagger.v3.oas.annotations.media.Schema
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.http.MediaType

@Tag(name = "Dev", description = "개발·테스트 전용 API (운영 환경 비활성화)")
interface DevUserApi {
    @Operation(
        summary = "유저 목록 조회",
        description = "등록된 모든 유저의 userId 와 nickname 을 반환한다. 개발 편의용.",
    )
    @ApiResponses(
        value = [
            ApiResponse(
                responseCode = "200",
                description = "유저 목록 반환",
                content = [
                    Content(
                        mediaType = MediaType.APPLICATION_JSON_VALUE,
                        schema = Schema(implementation = ApiResponseBody::class),
                    ),
                ],
            ),
        ],
    )
    fun listUsers(size: Int, cursor: String?): ApiResponseBody<List<DevUserSummaryResponse>>
}
