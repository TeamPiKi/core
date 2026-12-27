package com.depromeet.piki.tournament.controller

import com.depromeet.piki.common.response.ApiResponseBody
import com.depromeet.piki.image.controller.dto.ConfirmImageUploadRequest
import com.depromeet.piki.image.controller.dto.PresignedImageUploadRequest
import com.depromeet.piki.image.controller.dto.PresignedImageUploadResponse
import com.depromeet.piki.tournament.controller.dto.AddTournamentItemFromLinkRequest
import com.depromeet.piki.tournament.controller.dto.AddTournamentItemFromLinkResponse
import com.depromeet.piki.tournament.controller.dto.AddTournamentItemsFromImagesResponse
import com.depromeet.piki.tournament.controller.dto.AddTournamentItemsFromWishResponse
import com.depromeet.piki.tournament.controller.dto.AddTournamentItemsRequest
import com.depromeet.piki.tournament.controller.dto.TournamentItemDetailResponse
import com.depromeet.piki.tournament.controller.dto.UpdateTournamentItemRequest
import com.depromeet.piki.tournament.service.TournamentItemService
import com.depromeet.piki.tournament.service.TournamentService
import com.depromeet.piki.tournament.service.dto.ConfirmTournamentImageRegistrationCommand
import com.depromeet.piki.tournament.service.dto.DeleteTournamentItemCommand
import com.depromeet.piki.tournament.service.dto.GetTournamentItemQuery
import com.depromeet.piki.tournament.service.dto.PresignTournamentImageUploadsCommand
import jakarta.validation.Valid
import org.springframework.http.MediaType
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.ModelAttribute
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
@RequestMapping("/api/v1/tournaments")
class TournamentItemController(
    private val tournamentService: TournamentService,
    private val tournamentItemService: TournamentItemService,
) : TournamentItemApi {
    @GetMapping("/{tournamentId}/items/{tournamentItemId}")
    override fun getTournamentItem(
        @AuthenticationPrincipal userId: UUID,
        @PathVariable tournamentId: Long,
        @PathVariable tournamentItemId: Long,
    ): ApiResponseBody<TournamentItemDetailResponse> {
        val detail = tournamentService.getTournamentItem(GetTournamentItemQuery(userId = userId, tournamentId = tournamentId, tournamentItemId = tournamentItemId))
        return ApiResponseBody.ok(TournamentItemDetailResponse.from(detail))
    }

    @PostMapping("/{tournamentId}/items/wish")
    override fun addItemsFromWish(
        @AuthenticationPrincipal userId: UUID,
        @PathVariable tournamentId: Long,
        @Valid @RequestBody request: AddTournamentItemsRequest,
    ): ApiResponseBody<AddTournamentItemsFromWishResponse> {
        val tournamentItemIds = tournamentItemService.addItemsFromWish(request.toCommand(userId, tournamentId))
        return ApiResponseBody.ok(AddTournamentItemsFromWishResponse(tournamentItemIds))
    }

    @PostMapping("/{tournamentId}/items/link")
    override fun addItemFromLink(
        @AuthenticationPrincipal userId: UUID,
        @PathVariable tournamentId: Long,
        @Valid @RequestBody request: AddTournamentItemFromLinkRequest,
    ): ApiResponseBody<AddTournamentItemFromLinkResponse> {
        val tournamentItemId = tournamentItemService.addItemFromLink(request.toCommand(userId, tournamentId))
        return ApiResponseBody.ok(AddTournamentItemFromLinkResponse(tournamentItemId))
    }

    // 발급 단계에선 tournament_item 을 만들지 않아 201 이 아니다.
    @PostMapping("/{tournamentId}/items/images/presigned")
    override fun presignImageUploads(
        @AuthenticationPrincipal userId: UUID,
        @PathVariable tournamentId: Long,
        @RequestBody request: PresignedImageUploadRequest,
    ): ApiResponseBody<PresignedImageUploadResponse> {
        val command = PresignTournamentImageUploadsCommand(userId = userId, tournamentId = tournamentId, uploadFormats = request.toUploadFormats())
        val uploads = tournamentItemService.presignImageUploads(command)
        return ApiResponseBody.ok(PresignedImageUploadResponse.from(uploads))
    }

    // 이미지 등록 2단계 — 업로드 확정. 아이템이 실제로 추가되며 tournamentItemIds 를 200 으로 돌려준다.
    @PostMapping("/{tournamentId}/items/images/confirm")
    override fun confirmImageRegistration(
        @AuthenticationPrincipal userId: UUID,
        @PathVariable tournamentId: Long,
        @RequestBody request: ConfirmImageUploadRequest,
    ): ApiResponseBody<AddTournamentItemsFromImagesResponse> {
        val command = ConfirmTournamentImageRegistrationCommand(userId = userId, tournamentId = tournamentId, imageKeys = request.toImageKeys())
        val tournamentItemIds = tournamentItemService.confirmImageRegistration(command)
        return ApiResponseBody.ok(AddTournamentItemsFromImagesResponse(tournamentItemIds))
    }

    @PatchMapping("/{tournamentId}/items/{tournamentItemId}", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    override fun updateItem(
        @AuthenticationPrincipal userId: UUID,
        @PathVariable tournamentId: Long,
        @PathVariable tournamentItemId: Long,
        @Valid @ModelAttribute request: UpdateTournamentItemRequest,
    ): ApiResponseBody<Unit> {
        tournamentItemService.updateItem(request.toCommand(userId, tournamentId, tournamentItemId))
        return ApiResponseBody.ok()
    }

    @DeleteMapping("/{tournamentId}/items/{tournamentItemId}")
    override fun deleteItem(
        @AuthenticationPrincipal userId: UUID,
        @PathVariable tournamentId: Long,
        @PathVariable tournamentItemId: Long,
    ): ApiResponseBody<Unit> {
        tournamentService.deleteItem(DeleteTournamentItemCommand(userId = userId, tournamentId = tournamentId, tournamentItemId = tournamentItemId))
        return ApiResponseBody.ok()
    }
}
