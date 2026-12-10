package com.depromeet.piki.giveaway.controller

import com.depromeet.piki.common.response.ApiResponseBody
import com.depromeet.piki.giveaway.controller.dto.GiveawayCapturePresignRequest
import com.depromeet.piki.giveaway.controller.dto.GiveawayEntryRequest
import com.depromeet.piki.giveaway.controller.dto.GiveawayEntryResponse
import com.depromeet.piki.giveaway.controller.dto.MyGiveawayEntryResponse
import com.depromeet.piki.giveaway.service.GiveawayEntryService
import com.depromeet.piki.image.controller.dto.PresignedImageUpload
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/giveaways/entries")
class GiveawayController(
    private val giveawayEntryService: GiveawayEntryService,
) : GiveawayApi {
    @PostMapping("/capture-upload")
    override fun presignCapture(
        @AuthenticationPrincipal userId: UUID,
        @Valid @RequestBody request: GiveawayCapturePresignRequest,
    ): ApiResponseBody<PresignedImageUpload> {
        val upload = giveawayEntryService.presignCapture(request.toCommand(userId))
        return ApiResponseBody.ok(
            PresignedImageUpload(imageKey = upload.imageKey.value, uploadUrl = upload.uploadUrl, contentType = upload.contentType),
        )
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    override fun enter(
        @AuthenticationPrincipal userId: UUID,
        @RequestBody request: GiveawayEntryRequest,
    ): ApiResponseBody<GiveawayEntryResponse> =
        ApiResponseBody.created(GiveawayEntryResponse.from(giveawayEntryService.enter(request.toCommand(userId))))

    @GetMapping("/me")
    override fun getMyEntry(
        @AuthenticationPrincipal userId: UUID,
    ): ApiResponseBody<MyGiveawayEntryResponse> = ApiResponseBody.ok(MyGiveawayEntryResponse.from(giveawayEntryService.getMyEntry(userId)))
}
