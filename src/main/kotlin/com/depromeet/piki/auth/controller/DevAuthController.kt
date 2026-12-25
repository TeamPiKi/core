package com.depromeet.piki.auth.controller

import com.depromeet.piki.auth.controller.dto.DevUserCreateRequest
import com.depromeet.piki.auth.controller.dto.GuestCreateResponse
import com.depromeet.piki.auth.service.AuthService
import com.depromeet.piki.common.response.ApiResponseBody
import jakarta.validation.Valid
import org.springframework.context.annotation.Profile
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@Profile("!prod")
@RestController
@RequestMapping("/api/v1/dev")
class DevAuthController(
    private val authService: AuthService,
) : DevAuthApi {
    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    override fun createDevUser(
        @Valid @RequestBody request: DevUserCreateRequest,
    ): ApiResponseBody<GuestCreateResponse> {
        val result = authService.createMember(request.nickname)
        return ApiResponseBody.created(GuestCreateResponse.from(result.tokenPair, result.user))
    }

    @PostMapping("/{userId}/token")
    @ResponseStatus(HttpStatus.CREATED)
    override fun issueTokenForUser(
        @PathVariable userId: UUID,
    ): ApiResponseBody<GuestCreateResponse> {
        val result = authService.issueTokenForExistingUser(userId)
        return ApiResponseBody.created(GuestCreateResponse.from(result.tokenPair, result.user))
    }

    @GetMapping("/users/{userId}")
    override fun getUser(
        @PathVariable userId: UUID,
    ): ApiResponseBody<GuestCreateResponse> {
        val result = authService.issueTokenForExistingUser(userId)
        return ApiResponseBody.ok(GuestCreateResponse.from(result.tokenPair, result.user))
    }
}
