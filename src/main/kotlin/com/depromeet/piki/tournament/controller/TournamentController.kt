package com.depromeet.piki.tournament.controller

import com.depromeet.piki.common.response.ApiResponseBody
import com.depromeet.piki.tournament.controller.dto.CreateFromPlayCodeRequest
import com.depromeet.piki.tournament.controller.dto.CreateTournamentRequest
import com.depromeet.piki.tournament.controller.dto.CreateTournamentResponse
import com.depromeet.piki.tournament.controller.dto.GroupResultResponse
import com.depromeet.piki.tournament.controller.dto.JoinTournamentAsGuestRequest
import com.depromeet.piki.tournament.controller.dto.JoinTournamentAsGuestResponse
import com.depromeet.piki.tournament.controller.dto.UpdateInviteDurationRequest
import com.depromeet.piki.tournament.controller.dto.JoinTournamentRequest
import com.depromeet.piki.tournament.controller.dto.PlayLinkInfoResponse
import com.depromeet.piki.tournament.controller.dto.RecordMatchRequest
import com.depromeet.piki.tournament.controller.dto.RecordMatchResponse
import com.depromeet.piki.tournament.controller.dto.TournamentDetailResponse
import com.depromeet.piki.tournament.controller.dto.TournamentInvitePreviewResponse
import com.depromeet.piki.tournament.controller.dto.TournamentStartResponse
import com.depromeet.piki.tournament.controller.dto.TournamentSummaryResponse
import com.depromeet.piki.tournament.controller.dto.UpdateTournamentNicknameRequest
import com.depromeet.piki.tournament.domain.TournamentPlayType
import com.depromeet.piki.tournament.domain.TournamentStatus
import com.depromeet.piki.tournament.service.TournamentInviteService
import com.depromeet.piki.tournament.service.TournamentService
import com.depromeet.piki.tournament.service.dto.CreateFromPlayLinkCommand
import com.depromeet.piki.tournament.service.dto.CreatePlayLinkCommand
import com.depromeet.piki.tournament.service.dto.DeleteTournamentCommand
import com.depromeet.piki.tournament.service.dto.GetGroupResultQuery
import com.depromeet.piki.tournament.service.dto.GetInvitePreviewByCodeQuery
import com.depromeet.piki.tournament.service.dto.GetInvitePreviewQuery
import com.depromeet.piki.tournament.service.dto.GetTournamentQuery
import com.depromeet.piki.tournament.service.dto.GetTournamentsQuery
import com.depromeet.piki.tournament.service.dto.StartTournamentCommand
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDateTime
import java.util.UUID

@RestController
@RequestMapping("/api/v1/tournaments")
class TournamentController(
    private val tournamentService: TournamentService,
    private val tournamentInviteService: TournamentInviteService,
) : TournamentApi {

    @GetMapping
    override fun getTournaments(
        @AuthenticationPrincipal userId: UUID,
        @RequestParam(required = false) status: List<TournamentStatus>?,
        @RequestParam(required = false) playType: TournamentPlayType?,
        @RequestParam(required = false, defaultValue = "false") ownedOnly: Boolean,
        @RequestParam(required = false) limit: Int?,
    ): ApiResponseBody<List<TournamentSummaryResponse>> {
        val query = GetTournamentsQuery(userId = userId, statuses = status, playType = playType, ownedOnly = ownedOnly, limit = limit)
        val summaries = tournamentService.getTournaments(query)
        return ApiResponseBody.ok(summaries.map(TournamentSummaryResponse::from))
    }

    @GetMapping("/{tournamentId}")
    override fun getTournamentById(
        @AuthenticationPrincipal userId: UUID,
        @PathVariable tournamentId: Long,
    ): ApiResponseBody<TournamentDetailResponse> {
        val detail = tournamentService.getTournamentById(GetTournamentQuery(userId = userId, tournamentId = tournamentId))
        return ApiResponseBody.ok(TournamentDetailResponse.from(detail))
    }

    @GetMapping("/{tournamentId}/invite-preview")
    override fun getInvitePreview(
        // preview 는 permitAll — 토큰이 있으면 principal 이 채워지고, 없으면 null.
        @AuthenticationPrincipal userId: UUID?,
        @PathVariable tournamentId: Long,
    ): ApiResponseBody<TournamentInvitePreviewResponse> {
        val preview = tournamentService.getInvitePreview(GetInvitePreviewQuery(tournamentId = tournamentId, userId = userId))
        return ApiResponseBody.ok(TournamentInvitePreviewResponse.from(preview))
    }

    @GetMapping("/by-invite-code")
    override fun getInvitePreviewByCode(
        @AuthenticationPrincipal userId: UUID?,
        @RequestParam code: String,
    ): ApiResponseBody<TournamentInvitePreviewResponse> {
        val preview = tournamentService.getInvitePreviewByCode(GetInvitePreviewByCodeQuery(code = code, userId = userId))
        return ApiResponseBody.ok(TournamentInvitePreviewResponse.from(preview))
    }

    @GetMapping("/{tournamentId}/play-link-info")
    override fun getPlayLinkInfo(
        @PathVariable tournamentId: Long,
    ): ApiResponseBody<PlayLinkInfoResponse> {
        val info = tournamentService.getPlayLinkInfo(tournamentId)
        return ApiResponseBody.ok(PlayLinkInfoResponse.from(info))
    }

    @GetMapping("/{tournamentId}/group-result")
    override fun getGroupResult(
        @AuthenticationPrincipal userId: UUID,
        @PathVariable tournamentId: Long,
    ): ApiResponseBody<GroupResultResponse> {
        val result = tournamentService.getGroupResult(GetGroupResultQuery(userId = userId, tournamentId = tournamentId))
        return ApiResponseBody.ok(GroupResultResponse.from(result))
    }

    @PatchMapping("/{tournamentId}/nickname")
    override fun updateNickname(
        @AuthenticationPrincipal userId: UUID,
        @PathVariable tournamentId: Long,
        @Valid @RequestBody request: UpdateTournamentNicknameRequest,
    ): ApiResponseBody<Unit> {
        tournamentService.updateNickname(request.toCommand(userId, tournamentId))
        return ApiResponseBody.ok()
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    override fun create(
        @AuthenticationPrincipal userId: UUID,
        @Valid @RequestBody request: CreateTournamentRequest,
    ): ApiResponseBody<CreateTournamentResponse> {
        val result = tournamentService.create(request.toCommand(userId))
        return ApiResponseBody.created(CreateTournamentResponse.from(result))
    }

    @PostMapping("/{tournamentId}/start")
    override fun start(
        @AuthenticationPrincipal userId: UUID,
        @PathVariable tournamentId: Long,
    ): ApiResponseBody<TournamentStartResponse> {
        val result = tournamentService.start(StartTournamentCommand(userId = userId, tournamentId = tournamentId))
        return ApiResponseBody.ok(TournamentStartResponse.from(result))
    }

    @PostMapping("/{tournamentId}/join")
    override fun join(
        @AuthenticationPrincipal userId: UUID,
        @PathVariable tournamentId: Long,
        @Valid @RequestBody request: JoinTournamentRequest,
    ): ApiResponseBody<Unit> {
        tournamentInviteService.join(request.toCommand(userId, tournamentId))
        return ApiResponseBody.ok()
    }

    @PostMapping("/{tournamentId}/join/guest")
    @ResponseStatus(HttpStatus.CREATED)
    override fun joinAsGuest(
        @PathVariable tournamentId: Long,
        @Valid @RequestBody request: JoinTournamentAsGuestRequest,
    ): ApiResponseBody<JoinTournamentAsGuestResponse> {
        val result = tournamentInviteService.joinAsGuest(request.toCommand(tournamentId))
        return ApiResponseBody.created(JoinTournamentAsGuestResponse.from(result))
    }

    @PostMapping("/{tournamentId}/matches")
    override fun recordMatch(
        @AuthenticationPrincipal userId: UUID,
        @PathVariable tournamentId: Long,
        @Valid @RequestBody request: RecordMatchRequest,
    ): ApiResponseBody<RecordMatchResponse> {
        val result = tournamentService.recordMatch(request.toCommand(userId, tournamentId))
        return ApiResponseBody.ok(RecordMatchResponse.from(result))
    }

    @PostMapping("/{tournamentId}/play-link")
    override fun createPlayLink(
        @AuthenticationPrincipal userId: UUID,
        @PathVariable tournamentId: Long,
    ): ApiResponseBody<LocalDateTime> {
        val expiresAt = tournamentService.createPlayLink(CreatePlayLinkCommand(userId = userId, tournamentId = tournamentId))
        return ApiResponseBody.ok(expiresAt)
    }

    @PostMapping("/{sourceTournamentId}/from-play-link")
    override fun createFromPlayLink(
        @AuthenticationPrincipal userId: UUID,
        @PathVariable sourceTournamentId: Long,
    ): ApiResponseBody<Long> {
        // idempotent get-or-create: 신규 참여·기존 참여 이어하기 모두 200. 항상 "생성"이 아니므로 201 을 쓰지 않는다.
        val tournamentId = tournamentService.createFromPlayLink(CreateFromPlayLinkCommand(userId = userId, sourceTournamentId = sourceTournamentId))
        return ApiResponseBody.ok(tournamentId)
    }

    // 경로에 id 를 두지 않는다 - 코드로 들어오는 사람은 토너먼트 id 를 모른다. 그게 이 경로의 요점이다.
    @PostMapping("/from-play-code")
    override fun createFromPlayCode(
        @AuthenticationPrincipal userId: UUID,
        @Valid @RequestBody request: CreateFromPlayCodeRequest,
    ): ApiResponseBody<Long> {
        // from-play-link 와 같은 idempotent get-or-create 라 201 이 아니라 200 이다.
        val tournamentId = tournamentService.createFromPlayCode(request.toCommand(userId))
        return ApiResponseBody.ok(tournamentId)
    }

    @PatchMapping("/{tournamentId}/invite")
    override fun updateInviteExpiry(
        @AuthenticationPrincipal userId: UUID,
        @PathVariable tournamentId: Long,
        @Valid @RequestBody request: UpdateInviteDurationRequest,
    ): ApiResponseBody<LocalDateTime> {
        val newExpiresAt = tournamentService.updateInviteExpiry(request.toCommand(userId, tournamentId))
        return ApiResponseBody.ok(newExpiresAt)
    }

    @DeleteMapping("/{tournamentId}")
    override fun deleteTournament(
        @AuthenticationPrincipal userId: UUID,
        @PathVariable tournamentId: Long,
    ): ApiResponseBody<Unit> {
        tournamentService.deleteTournament(DeleteTournamentCommand(userId = userId, tournamentId = tournamentId))
        return ApiResponseBody.ok()
    }
}
