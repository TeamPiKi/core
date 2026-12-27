package com.depromeet.piki.tournament.service

import com.depromeet.piki.item.domain.CardQuery
import com.depromeet.piki.item.domain.ItemSnapshot
import com.depromeet.piki.item.repository.ItemRepository
import com.depromeet.piki.item.service.ItemCard
import com.depromeet.piki.item.service.ItemCardService
import com.depromeet.piki.tournament.domain.RoundBracket
import com.depromeet.piki.tournament.domain.Tournament
import com.depromeet.piki.tournament.domain.TournamentException
import com.depromeet.piki.tournament.domain.TournamentHistory
import com.depromeet.piki.tournament.domain.TournamentItem
import com.depromeet.piki.tournament.domain.TournamentStatus
import com.depromeet.piki.tournament.domain.TournamentUser
import com.depromeet.piki.tournament.event.TournamentCompleted
import com.depromeet.piki.tournament.event.TournamentItemAdded
import com.depromeet.piki.tournament.event.TournamentItemDeleted
import com.depromeet.piki.tournament.event.TournamentJoined
import com.depromeet.piki.tournament.event.TournamentPlayedFromLink
import com.depromeet.piki.tournament.event.TournamentResultReady
import com.depromeet.piki.tournament.event.TournamentStarted
import com.depromeet.piki.tournament.repository.TournamentItemRepository
import com.depromeet.piki.tournament.repository.TournamentRepository
import com.depromeet.piki.tournament.repository.TournamentUserRepository
import com.depromeet.piki.tournament.service.dto.AddTournamentItemsFromWishCommand
import com.depromeet.piki.tournament.service.dto.CreateFromPlayCodeCommand
import com.depromeet.piki.tournament.service.dto.CreateFromPlayLinkCommand
import com.depromeet.piki.tournament.service.dto.CreatePlayLinkCommand
import com.depromeet.piki.tournament.service.dto.CreateTournamentCommand
import com.depromeet.piki.tournament.service.dto.CreateTournamentResult
import com.depromeet.piki.tournament.service.dto.DeleteTournamentCommand
import com.depromeet.piki.tournament.service.dto.DeleteTournamentItemCommand
import com.depromeet.piki.tournament.service.dto.GetGroupResultQuery
import com.depromeet.piki.tournament.service.dto.GetInvitePreviewByCodeQuery
import com.depromeet.piki.tournament.service.dto.GetInvitePreviewQuery
import com.depromeet.piki.tournament.service.dto.GetTournamentItemQuery
import com.depromeet.piki.tournament.service.dto.GetTournamentQuery
import com.depromeet.piki.tournament.service.dto.GetTournamentsQuery
import com.depromeet.piki.tournament.service.dto.GroupItemResult
import com.depromeet.piki.tournament.service.dto.GroupResult
import com.depromeet.piki.tournament.service.dto.JoinTournamentCommand
import com.depromeet.piki.tournament.service.dto.ParticipantSummaryResult
import com.depromeet.piki.tournament.service.dto.PlayLinkInfoResult
import com.depromeet.piki.tournament.service.dto.RankedItemResult
import com.depromeet.piki.tournament.service.dto.RecordMatchCommand
import com.depromeet.piki.tournament.service.dto.RecordMatchResult
import com.depromeet.piki.tournament.service.dto.StartTournamentCommand
import com.depromeet.piki.tournament.service.dto.StartTournamentItemResult
import com.depromeet.piki.tournament.service.dto.StartTournamentResult
import com.depromeet.piki.tournament.service.dto.TournamentDetailResult
import com.depromeet.piki.tournament.service.dto.TournamentInvitePreviewResult
import com.depromeet.piki.tournament.service.dto.TournamentItemDetailResult
import com.depromeet.piki.tournament.service.dto.TournamentSummaryResult
import com.depromeet.piki.tournament.service.dto.UpdateInviteExpiryCommand
import com.depromeet.piki.tournament.service.dto.UpdateTournamentNicknameCommand
import com.depromeet.piki.user.domain.IdentityType
import com.depromeet.piki.user.domain.User
import com.depromeet.piki.user.domain.UserException
import com.depromeet.piki.user.repository.UserRepository
import com.depromeet.piki.user.service.DefaultProfileImages
import com.depromeet.piki.wishlist.repository.WishMemoRepository
import com.depromeet.piki.wishlist.repository.WishRepository
import io.micrometer.core.instrument.MeterRegistry
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import java.util.UUID

@Service
class TournamentService(
    private val tournamentUserRepository: TournamentUserRepository,
    private val tournamentRepository: TournamentRepository,
    private val tournamentItemRepository: TournamentItemRepository,
    private val userRepository: UserRepository,
    private val itemRepository: ItemRepository,
    private val itemCardService: ItemCardService,
    private val wishRepository: WishRepository,
    private val wishMemoRepository: WishMemoRepository,
    private val defaultProfileImages: DefaultProfileImages,
    private val eventPublisher: ApplicationEventPublisher,
    private val meterRegistry: MeterRegistry,
) {
    // 게스트 차단은 아이템 등록 한도(ItemQuotaGuard)가 오너 계정 키라, 무한 발급되는 게스트가 오너면 계정 갈아타기로 리셋되기 때문(#904).
    // 탈퇴 차단은 anonymize 가 행을 남겨 토큰 무효화 부분 실패 창에서 죽은 계정이 생성할 수 있기 때문(#691).
    // users 행 부재는 허용한다(findById + Elvis). 인증만 되면 행 없이도 호출되던 계약을 404 로 바꾸지 않기 위해서다.
    private fun requireMember(userId: UUID) {
        val user = userRepository.findById(userId) ?: return
        user.deletedAt?.let { throw UserException.deletedUser() }
        if (user.identityType != IdentityType.MEMBER) throw TournamentException.guestCannotCreateTournament()
    }

    @Transactional
    fun create(command: CreateTournamentCommand): CreateTournamentResult {
        requireMember(command.userId)
        val inviteCode = generateUniqueInviteCode()
        val inviteExpiresAt =
            LocalDateTime
                .now()
                .plusMinutes(command.inviteDurationMinutes)
        val tournament =
            tournamentRepository.saveTournament(
                Tournament(
                    ownerTournamentUserId = 0L,
                    name = command.name,
                    inviteCode = inviteCode,
                    inviteExpiresAt = inviteExpiresAt,
                ),
            )
        val tournamentUser =
            tournamentUserRepository.save(
                // 토너먼트 닉네임은 생성 시점 프로필 닉네임으로 채운다(#1018) — 이후 프로필 수정과 분리.
                // 여기는 participantNicknameFor 를 거치지 않는다 — 방금 만든 판이라 다른 참여자가 없어
                // 겹칠 대상이 없고, 질의 한 번을 아낀다. 뒤따르는 참여(join·joinAsPlayer)가 그 구분을 맡는다.
                TournamentUser(tournament.getId(), command.userId, nicknameOf(command.userId)),
            )
        tournament.assignOwner(tournamentUser.getId())
        return CreateTournamentResult(
            tournamentId = tournament.getId(),
            inviteCode = inviteCode,
            inviteExpiresAt = inviteExpiresAt,
        )
    }

    // 토너먼트 닉네임 fill 용 — 참여 시점의 프로필 닉네임을 스냅샷한다(#1018). 유저가 없으면(이례) null → 표시 시 폴백.
    private fun nicknameOf(userId: UUID): String? = userRepository.findById(userId)?.nickname

    // 참여 행에 박을 표시명을 정한다. 프로필 닉네임을 그대로 쓰되, 같은 판에 그 표시명이 이미 있으면
    // 뒤에 숫자를 붙여 구분한다(#1287).
    //
    // 왜 필요한가: 프로필 닉네임 중복이 허용되면서 "이름이 같은 두 사람이 한 판에 들어오면 둘 다 같은
    // 이름으로 보이는" 경로가 열렸다. 참여자가 고른 이름이 아니라 프로필 이름이 복사되는 자리라,
    // 참여를 409 로 막는 대신 서버가 구분해 준다 — 이름 때문에 막히지 않는 것이 중복 허용의 취지다.
    // 마음에 안 들면 대기실에서 PATCH /nickname 으로 바꾼다(그쪽은 명시 입력이라 충돌 시 409).
    //
    // 접미사가 한 자리로 끝나는 근거: 참가자 상한이 8명이라 같은 base 가 최대 8개다. 호출 시점에
    // 기존 참여자는 7명 이하이므로(정원 검사가 먼저 걸린다) base 와 2..8 중 하나는 반드시 빈다.
    // 길이 상한(10자)을 넘지 않게 base 를 잘라 붙인다.
    private fun participantNicknameFor(
        tournamentId: Long,
        userId: UUID,
    ): String? {
        val base = nicknameOf(userId) ?: return null
        if (!tournamentUserRepository.existsNicknameInTournament(tournamentId, base)) return base
        (2..TOURNAMENT_MAX_PARTICIPANT_COUNT).forEach { n ->
            val suffix = n.toString()
            val candidate = base.take(User.NICKNAME_MAX_LENGTH - suffix.length) + suffix
            if (!tournamentUserRepository.existsNicknameInTournament(tournamentId, candidate)) return candidate
        }
        error("참여 표시명 후보 소진 — 정원 검사가 먼저 걸려야 한다. tournamentId=$tournamentId")
    }

    // 리다이렉트 shim(#1027 Phase 3) — 클론 id 로 온 요청을 ROOT 로 해소한다. Phase 2 백필로 모든 플레이가 ROOT
    // 참여 행으로 평탄화됐고, 클론 행은 4-2단계 제거 전까지 리다이렉트 껍데기로만 남는다. 클라이언트가 공유·이전
    // 세션 URL 로 클론 id 를 보내도 ROOT 로 이어지게 한다. sourceTournamentId 가 없으면(ROOT) 자기 자신이다.
    // 해소할 때마다 CloneRedirectMetrics 를 올린다(#1188) — 이 값이 0 으로 머물러야 shim 을 지울 수 있다.
    private fun rootOf(tournament: Tournament): Tournament =
        tournament.sourceTournamentId
            ?.let {
                recordCloneResolved()
                tournamentRepository.findTournamentById(it) ?: throw TournamentException.notFoundTournament()
            }
            ?: tournament

    // rootOf 의 for-update 판(상태 전이 경로용). ROOT 행에 락을 잡는다.
    private fun rootForUpdate(tournament: Tournament): Tournament =
        tournament.sourceTournamentId
            ?.let {
                recordCloneResolved()
                tournamentRepository.findTournamentByIdForUpdate(it)
                    ?: throw TournamentException.notFoundTournament()
            }
            ?: tournament

    private fun recordCloneResolved() = CloneRedirectMetrics.record(meterRegistry, CloneRedirectMetrics.KIND_RESOLVED)

    // 이 토너먼트에서 쓸 참여 닉네임만 바꾼다(#1018) — 유저 프로필(users.nickname)은 건드리지 않는다.
    // 요청자가 참여한 토너먼트여야 한다(그 tournamentId 의 TU 소유자). 아니면 접근 불가(403).
    // 주최자·멤버·플레이 링크 참여자 모두 그 토너먼트의 참여 행을 가지므로 같은 tournamentId 로 부른다(#1027).
    @Transactional
    fun updateNickname(command: UpdateTournamentNicknameCommand) {
        // 클론 id 로 와도 ROOT 로 해소한다(#1027) — 백필 후 클론 shell 엔 참여 행이 없어, 옛 클론 URL 로 닉네임을
        // 바꾸면 ROOT 참여자여도 못 찾는다. 존재하는 토너먼트의 sourceTournamentId 로만 해소해 미존재는 기존대로
        // forbidden(403) 을 유지한다(신규 404 계약을 만들지 않음).
        val effectiveTournamentId =
            tournamentRepository
                .findTournamentById(command.tournamentId)
                ?.sourceTournamentId
                ?.also { recordCloneResolved() }
                ?: command.tournamentId
        // 중복 검사 전에 ROOT 행을 잠근다. 게스트 합류(createGuestAndJoin)가 같은 행을 잠그므로, 두 경로가
        // 같은 토너먼트에서 같은 닉네임을 동시에 들고 와도 직렬화된다. 잠금 없이 검사하면 둘 다 "없다" 로
        // 판정해 같은 판에 같은 이름 둘이 남는다 — (tournament_id, nickname) 유니크가 없어 DB 가 못 막는다.
        // 잠금을 검사보다 먼저 얻는 이유: 뒤에 두면 비잠금 읽기의 스냅샷으로 판정해 상대가 커밋한 행을 놓친다.
        //
        // 결과를 쓰지 않고 버린다 — 미존재 토너먼트에 404 를 새로 만들지 않기 위해서다. 잠글 행이 없으면
        // 아래 참여 행 조회가 비어 기존대로 403 이 나간다(이 메서드의 기존 계약).
        tournamentRepository.findTournamentByIdForUpdate(effectiveTournamentId)
        val tournamentUser =
            tournamentUserRepository.findByTournamentIdAndUserId(effectiveTournamentId, command.userId)
                ?: throw TournamentException.forbiddenTournament()
        ensureNicknameAvailable(effectiveTournamentId, command.nickname, command.userId)
        tournamentUser.rename(command.nickname)
        tournamentUserRepository.save(tournamentUser)
    }

    // 참여 닉네임은 그 토너먼트 안에서만 유일하다(#1287). 프로필 닉네임 풀(users)과도, 다른 토너먼트의 참여
    // 닉네임과도 겹쳐도 된다 — 구분이 필요한 범위가 한 토너먼트의 대기실·진행·결과 화면이기 때문이다.
    // 자기 자신은 제외해 자기 닉네임으로 다시 설정하는 흐름이 통과한다.
    //
    // UNIQUE 로 걸지 않고 앱 레이어 검사로 둔다 — 레거시 행의 nickname 이 NULL 이고(프로필 닉으로 폴백),
    // (tournament_id, nickname) 유니크는 그 NULL 들을 중복으로 세지 않아 보호가 고르지 않다. 좁은 race 창은 감수한다.
    private fun ensureNicknameAvailable(
        tournamentId: Long,
        nickname: String,
        requesterId: UUID,
    ) {
        if (tournamentUserRepository.existsNicknameInTournamentExcludingUser(tournamentId, nickname, requesterId)) {
            throw UserException.duplicateNickname()
        }
    }

    @Transactional
    fun join(command: JoinTournamentCommand) {
        val tournament =
            tournamentRepository.findTournamentByIdForUpdate(command.tournamentId)
                ?: throw TournamentException.notFoundTournament()
        tournament.checkJoinable(command.inviteCode)
        tournamentUserRepository
            .findByTournamentIdAndUserId(command.tournamentId, command.userId)
            ?.let { throw TournamentException.alreadyParticipant() }
        if (tournamentUserRepository.countByTournamentId(command.tournamentId) >= TOURNAMENT_MAX_PARTICIPANT_COUNT) {
            throw TournamentException.participantLimitExceeded()
        }
        tournamentUserRepository.save(TournamentUser(command.tournamentId, command.userId, participantNicknameFor(command.tournamentId, command.userId)))
        // 참여가 커밋된 뒤에만 구독자에게 전달되도록 트랜잭션 안에서 발행한다 (롤백 시 미발행).
        eventPublisher.publishEvent(TournamentJoined(tournamentId = command.tournamentId, actorId = command.userId))
    }

    // 아이템 등록 한도(#339)를 차감하지 않는다 — 위시에 이미 있는 item 을 참조만 하므로 새 파싱·LLM 호출이 없다.
    // 그 item 을 위시에 담을 때 이미 한 번 차감됐다. 차감 여부의 기준은 경로가 아니라 "새 파싱 작업이 큐에
    // 들어가는가" 이고, 이동은 여기 해당하지 않는다(같은 기준으로 새로고침은 파싱이 한 번 더 돌아 차감한다).
    @Transactional
    fun addItemsFromWish(command: AddTournamentItemsFromWishCommand): List<Long> {
        val tournament =
            tournamentRepository.findTournamentByIdForUpdate(command.tournamentId)
                ?: throw TournamentException.notFoundTournament()
        tournament.checkItemsAddable(meterRegistry)
        tournamentUserRepository.findByTournamentIdAndUserId(command.tournamentId, command.userId)
            ?: throw TournamentException.forbiddenTournament()
        val existingTournamentItems = tournamentItemRepository.findAllByTournamentId(command.tournamentId)
        val existingItemIds = existingTournamentItems.mapNotNull { it.itemId }.toSet()
        // 요청 내 중복 확인 — wishCount 는 unique itemId 기준이라 먼저 걸러야 정확하다
        val requestedItemIds = command.itemIds.toSet()
        if (requestedItemIds.size != command.itemIds.size) throw TournamentException.duplicateTournamentItem()
        val wishes = wishRepository.findByItemIdsAndUserId(command.itemIds, command.userId)
        if (!wishes.mapNotNull { it.itemId }.containsAll(requestedItemIds)) throw TournamentException.itemNotInWishlist()
        if (requestedItemIds.any { it in existingItemIds }) throw TournamentException.duplicateTournamentItem()
        if (existingTournamentItems.size + command.itemIds.size > TOURNAMENT_MAX_ITEM_COUNT) {
            throw TournamentException.tooManyTournamentItems()
        }
        val foundItems = itemRepository.findByIds(command.itemIds)
        val foundItemIds =
            foundItems
                .map { it.getId() }
                .toSet()
        if (command.itemIds.any { it !in foundItemIds }) throw TournamentException.notFoundItems()
        // 판정은 카드에 뜨는 값으로 한다(#858). 위시 카드는 아이템이 있어 파싱 중·실패가 없고 미완성만 걸린다
        requireEntryEligible(
            itemCardService.cardsOf(wishes.map { it.cardQuery() }).values,
            TournamentException::itemIncomplete,
            TournamentException::itemNotReady,
        )
        val savedItemIds =
            tournamentItemRepository
                .saveAll(command.itemIds.map { TournamentItem(tournamentId = command.tournamentId, userId = command.userId, itemId = it) })
                .map { it.getId() }
        // 여러 개를 한 번에 추가해도 "아이템이 추가됐다"는 사실은 1건이라 이벤트도 1회만 발행한다.
        eventPublisher.publishEvent(TournamentItemAdded(tournamentId = command.tournamentId, actorId = command.userId))
        return savedItemIds
    }

    @Transactional
    fun start(command: StartTournamentCommand): StartTournamentResult {
        // 상태 전이(PENDING→IN_PROGRESS) + 이벤트 발행을 하므로 행 락으로 읽는다. 락 없이 읽으면 동시 요청이 둘 다
        // PENDING 검증을 통과해 TournamentStarted 를 중복 발행(참가자에게 시작 알림 중복 도달)할 수 있다.
        // 다른 상태 전이 메서드(join·recordMatch 등)와 동일한 forUpdate 패턴. 클론 id 로 와도 ROOT 로 해소해 락을 잡는다.
        val requested =
            tournamentRepository.findTournamentByIdForUpdate(command.tournamentId)
                ?: throw TournamentException.notFoundTournament()
        val tournament = rootForUpdate(requested)
        val callerTU =
            tournamentUserRepository.findByTournamentIdAndUserId(tournament.getId(), command.userId)
                ?: throw TournamentException.forbiddenTournament()
        return if (callerTU.getId() == tournament.ownerTournamentUserId) {
            startAsOwner(tournament, callerTU, command.userId, tournament.getId())
        } else {
            startAsMember(tournament, callerTU)
        }
    }

    private fun startAsOwner(
        tournament: Tournament,
        owner: com.depromeet.piki.tournament.domain.TournamentUser,
        userId: UUID,
        tournamentId: Long,
    ): StartTournamentResult {
        if (!tournament.isPending()) throw TournamentException.notPendingTournament()
        val tournamentItems = tournamentItemsOf(tournament)
        if (tournamentItems.size !in TOURNAMENT_MIN_ITEM_COUNT..TOURNAMENT_MAX_ITEM_COUNT) {
            throw TournamentException.invalidItemCount()
        }
        // 아이템 행을 잠가 버전 생성과 직렬화한다. 이 뒤로 생기는 버전은 시작 시각보다 늦다
        val itemIds = tournamentItems.mapNotNull { it.itemId }
        if (itemRepository.findByIdsForUpdate(itemIds).size != itemIds.distinct().size) throw TournamentException.notFoundItems()
        // 잠금을 기다리는 동안 커밋된 버전도 시작 시각 기준 값에 들어가므로 판정도 그 버전까지 본다
        val cardById = lockedCardsOf(tournament, tournamentItems)
        requireEntryEligible(
            cardById.values,
            TournamentException::itemIncompleteToStart,
            TournamentException::itemNotReadyToStart,
        )
        for (tournamentItem in tournamentItems) {
            tournamentItem.requireValue(cardById).price ?: throw TournamentException.itemPriceRequired()
        }
        tournament.start()
        // #1027: 정의 상태(tournament.start)와 함께 주최자 참여 행도 플레이 시작으로 전이한다 — 주최자는 시작 즉시
        // 자기 판을 진행하므로 참여 진행이 곧 IN_PROGRESS 다. 이후 읽기는 이 참여 status 로 화면을 분기한다.
        owner.startPlaying()
        // 시작이 커밋된 뒤에만 참가자에게 전달되도록 트랜잭션 안에서 발행한다 (롤백 시 미발행).
        eventPublisher.publishEvent(TournamentStarted(tournamentId = tournamentId, actorId = userId))
        return startResultOf(tournamentId, tournamentItems, cardById)
    }

    // #1027: 멤버·게스트의 "시작" 은 클론 생성이 아니라 자기 ROOT 참여 행을 플레이 시작으로 전이하는 것이다.
    // 클론이 사라져 한 사람의 진행은 참여 행 status 하나가 온전히 표현한다. 반환 id 는 항상 ROOT 다.
    private fun startAsMember(
        root: Tournament,
        callerTU: com.depromeet.piki.tournament.domain.TournamentUser,
    ): StartTournamentResult {
        // 주최자가 구성을 잠그고 시작한(PENDING 아님) 뒤에만 멤버가 자기 플레이를 시작할 수 있다.
        if (root.isPending()) throw TournamentException.notInProgressTournament()

        val effectiveItems = tournamentItemsOf(root)
        require(effectiveItems.isNotEmpty()) { "ROOT 토너먼트에 아이템 없음 — tournamentId=${root.getId()}" }

        // 아직 시작 전(PENDING)이면 플레이 시작으로 전이한다. 이미 시작·완료했으면(재호출) 그대로 두고 아이템만
        // 돌려준다 — start 를 멱등하게 만들어 재탭·재진입이 500(check 위반)이 아니라 같은 판을 다시 받게 한다.
        if (callerTU.status == TournamentStatus.PENDING) {
            callerTU.startPlaying()
            tournamentUserRepository.save(callerTU)
        }

        return startResultOf(root.getId(), effectiveItems, cardsOf(root, effectiveItems))
    }

    private fun startResultOf(
        tournamentId: Long,
        tournamentItems: List<TournamentItem>,
        cardById: Map<Long, ItemCard>,
    ): StartTournamentResult =
        StartTournamentResult(
            tournamentId = tournamentId,
            items =
                tournamentItems
                    .map { item ->
                        val snapshot = item.requireValue(cardById)
                        StartTournamentItemResult(
                            tournamentItemId = item.getId(),
                            name = snapshot.name,
                            price = snapshot.price,
                            originalPrice = snapshot.originalPrice,
                            discountRate = snapshot.discountRate,
                            currency = snapshot.currency,
                            imageUrl = snapshot.imageUrl,
                        )
                    }.sortedWith(compareBy({ it.price }, { it.tournamentItemId })),
        )

    @Transactional(readOnly = true)
    fun getTournamentById(query: GetTournamentQuery): TournamentDetailResult {
        val requested =
            tournamentRepository.findTournamentById(query.tournamentId)
                ?: throw TournamentException.notFoundTournament()
        // 클론 id 로 와도 ROOT 로 해소한다(#1027) — 모든 참여·플레이가 ROOT 참여 행에 있으므로 요청자 조회도 ROOT 기준.
        val tournament = rootOf(requested)
        val currentUser =
            tournamentUserRepository.findByTournamentIdAndUserId(tournament.getId(), query.userId)
                ?: throw TournamentException.forbiddenTournament()
        val isOwner = currentUser.getId() == tournament.ownerTournamentUserId

        // #1027: 화면 분기는 전역 tournament.status 가 아니라 요청자의 참여 행 status 로 한다.
        //  PENDING     — 아직 시작 전. tournament 가 PENDING(구성중)이면 일반 대기실, IN_PROGRESS(주최자 시작함)면
        //                ownerStarted 로 "지금 시작하세요" 를 분기한다.
        //  IN_PROGRESS — 본인 판 진행 중. 본인 히스토리로 브래킷을 파생한다.
        //  COMPLETED   — 본인 판 완료. 순위·그룹 결과.
        return when (currentUser.status) {
            TournamentStatus.PENDING -> buildPending(tournament, isOwner, ownerStarted = !tournament.isPending(), viewerId = query.userId)
            TournamentStatus.IN_PROGRESS -> buildInProgress(tournament, currentUser, isOwner)
            TournamentStatus.COMPLETED -> {
                val histories =
                    tournamentRepository.findHistoriesByTournamentIdAndTournamentUserId(
                        tournament.getId(),
                        currentUser.getId(),
                    )
                buildCompleted(
                    tournament,
                    histories,
                    computeGroupFlags(tournament),
                    isOwner,
                    canAddItemForTournament(tournament, query.userId),
                )
            }
        }
    }

    // 대기실/시작대기 응답(#1027). ownerStarted=false 면 일반 대기실(구성중), true 면 주최자가 이미 시작해
    // 이 참여자만 아직 자기 플레이를 시작하지 않은 상태 — 클라가 "지금 시작하세요" UI 를 분기한다.
    private fun buildPending(
        tournament: Tournament,
        isOwner: Boolean,
        ownerStarted: Boolean,
        viewerId: UUID,
    ): TournamentDetailResult.Pending {
        val tournamentItems = tournamentItemsOf(tournament)
        val cardById = cardsOf(tournament, tournamentItems)
        val tournamentUsers = tournamentUserRepository.findByTournamentId(tournament.getId())
        val itemCountByUserId = tournamentItems.groupingBy { it.userId }.eachCount()
        return TournamentDetailResult.Pending(
            tournamentId = tournament.getId(),
            name = tournament.name,
            inviteCode = tournament.inviteCode,
            inviteExpiresAt = tournament.inviteExpiresAt,
            items = tournamentItems.map { toItemDetail(it, cardById) },
            participants = toParticipantDetails(
                tournamentUsers,
                tournament.ownerTournamentUserId,
                viewerId,
                itemCountByUserId,
            ),
            isOwner = isOwner,
            isRoot = true,
            sourceTournamentId = null,
            ownerStarted = ownerStarted,
        )
    }

    // 참가자 목록 조립 — 주최자 배지(isHost)와 노출 순서를 한 자리에서 책임진다(#1062).
    //
    // 순서는 본인 → 주최자 → 그 외 참여자(입장 순)로 서버가 확정해 내린다. 클라가 정렬하면 화면마다 규칙이 갈리고,
    // "본인" 판정에 필요한 요청자 신원이 응답에는 없어 클라가 userId 를 비교해야 한다.
    // 내가 주최자면 두 조건을 모두 만족해 자연히 맨 앞이다.
    // 입장 순은 TU 의 auto-increment id — 참여 시각 컬럼이 따로 없고, 행 생성 순서가 곧 입장 순서다.
    private fun toParticipantDetails(
        tournamentUsers: List<TournamentUser>,
        ownerTournamentUserId: Long,
        viewerId: UUID,
        itemCountByUserId: Map<UUID, Int>,
    ): List<TournamentDetailResult.ParticipantDetail> {
        val userById = userRepository
            .findByIds(tournamentUsers.map { it.userId }.toSet())
            .associateBy { it.id }
        return tournamentUsers
            .sortedWith(
                compareBy(
                    { it.userId != viewerId },
                    { it.getId() != ownerTournamentUserId },
                    { it.getId() },
                ),
            ).map { tu ->
                // users 행이 없어도(인증됐으나 users 행 부재 — requireMember 가 허용) 참여 행은 응답에 남긴다(#1027).
                // mapNotNull 로 떨구면 참가자 수(DB 카운트, #1062)와 목록이 어긋나고 본인도 대기실에서 사라진다.
                // 행이 없으면 알 수 없는 유저로 간주 — 마스킹 프사 + isWithdrawn=true 로 FE 가 "유저 알수없음" 을 렌더한다.
                val user = userById[tu.userId]
                TournamentDetailResult.ParticipantDetail(
                    userId = tu.userId,
                    // 토너먼트 닉네임 우선, 레거시(NULL)면 프로필 닉네임, 그것도 없으면 알 수 없음(#1018)
                    nickname = tu.nickname ?: user?.nickname ?: UNKNOWN_PARTICIPANT_NICKNAME,
                    profileImage = user?.profileImage ?: defaultProfileImages.masked(),
                    isWithdrawn = user?.isActive()?.not() ?: true,
                    isHost = tu.getId() == ownerTournamentUserId,
                    itemCount = itemCountByUserId[tu.userId] ?: 0,
                )
            }
    }

    // 진행 중 화면(#1027) — 요청자 본인 히스토리로 현재 라운드·브래킷·남은 아이템을 파생한다.
    private fun buildInProgress(
        tournament: Tournament,
        currentUser: com.depromeet.piki.tournament.domain.TournamentUser,
        isOwner: Boolean,
    ): TournamentDetailResult.InProgress {
        // 본인 history만 사용 — 다른 참여자의 매치는 본인 진행 상태에 영향을 주지 않는다.
        val histories =
            tournamentRepository.findHistoriesByTournamentIdAndTournamentUserId(
                tournament.getId(),
                currentUser.getId(),
            )
        // 히스토리는 currentRound ASC, id ASC 정렬이라 lastOrNull()은 라운드가 바뀌면 틀림 — ID 최대값이 가장 최근 매치
        val lastHistory =
            histories
                .maxByOrNull { it.getId() }
                ?.let { TournamentDetailResult.HistoryEntry.from(it) }
        val allTournamentItems = tournamentItemsOf(tournament)
        val currentRound = computeExpectedRound(allTournamentItems.size, histories)
        // 브래킷 파생이 라운드 시작 시점 집합(= remainingItems 의 상위집합)을 쓰므로 전체 아이템의 값을 잡는다.
        val cardById = cardsOf(tournament, allTournamentItems)
        // 단일 패스: 탈락 아이템 + 현재 라운드 대결 완료 아이템 동시 수집
        val eliminatedItemIds = mutableSetOf<Long>()
        val foughtInCurrentRoundIds = mutableSetOf<Long>()
        for (h in histories) {
            eliminatedItemIds.add(h.loser())
            if (h.currentRound == currentRound) {
                foughtInCurrentRoundIds.add(h.firstTournamentItemId)
                foughtInCurrentRoundIds.add(h.secondTournamentItemId)
            }
        }
        // 생존 중(탈락 X) + 현재 라운드 미대결 아이템
        val remainingItems =
            allTournamentItems
                .filter { item -> item.getId() !in eliminatedItemIds && item.getId() !in foughtInCurrentRoundIds }
                .map { toItemDetail(it, cardById) }
                .sortedWith(compareBy({ it.price }, { it.tournamentItemId }))
        val bracket = deriveBracket(allTournamentItems, cardById, histories, currentRound, currentUser.getId())
        return TournamentDetailResult.InProgress(
            tournamentId = tournament.getId(),
            name = tournament.name,
            currentRound = currentRound,
            lastHistory = lastHistory,
            remainingItems = remainingItems,
            currentMatch =
                bracket
                    .firstUnplayed(playedPairsIn(histories, currentRound))
                    ?.let { toMatchDetail(it, allTournamentItems, cardById) },
            isOwner = isOwner,
            isRoot = true,
            sourceTournamentId = null,
        )
    }

    @Transactional(readOnly = true)
    fun getTournamentItem(query: GetTournamentItemQuery): TournamentItemDetailResult {
        val requested =
            tournamentRepository.findTournamentById(query.tournamentId)
                ?: throw TournamentException.notFoundTournament()
        // 클론 id 로 와도 ROOT 로 해소한다(#1027). 아이템 행은 항상 ROOT 소속이라 ROOT id 로 스코프 검사한다(#977).
        val tournament = rootOf(requested)
        tournamentUserRepository.findByTournamentIdAndUserId(tournament.getId(), query.userId)
            ?: throw TournamentException.forbiddenTournament()
        val tournamentItem =
            tournamentItemRepository.findById(query.tournamentItemId)
                ?: throw TournamentException.notFoundTournamentItem()
        if (tournamentItem.tournamentId != tournament.getId()) throw TournamentException.notFoundTournamentItem()
        val card = itemCardService.cardOf(tournamentItem.cardQuery(tournament))
        val itemId = tournamentItem.itemId
        return TournamentItemDetailResult(
            tournamentItemId = tournamentItem.getId(),
            itemId = itemId,
            sourceUrl = card.sourceLink?.toString(),
            name = card.display?.name,
            imageUrl = card.display?.imageUrl,
            price = card.display?.price,
            originalPrice = card.display?.originalPrice,
            discountRate = card.display?.discountRate,
            currency = card.display?.currency,
            status = card.status,
            memo = itemId?.let { wishMemoOf(it, query.userId) },
        )
    }

    @Transactional(readOnly = true)
    fun getTournaments(query: GetTournamentsQuery): List<TournamentSummaryResult> {
        query.limit?.let { if (it < 1) throw TournamentException.invalidLimit() }

        // 가시성 필터·playType·최근순·limit 을 쿼리가 끝낸다. 가시성·상태는 전역 status 가 아니라 내 참여 행 status 로
        // 판정한다(#882·#1027) — 방장이 완료해도 아직 안 끝낸 참여자에게는 진행중으로 보인다.
        // ownedOnly=true(홈)는 참여 갈래를 꺼 "내가 owner 인 것" 만 노출한다. status 와는 AND 로 걸린다.
        // playType 은 파생 상태라 앱에서 거르면 limit 이 먼저 걸려 요구한 개수보다 적게 나온다 (쿼리에서 함께 판정).
        // 참가자·썸네일은 남은 토너먼트에 대해서만 읽는다 (홈 카드 limit=3 이 내 전체 이력을 선로드하지 않게).
        val limited = tournamentRepository.findVisibleByUserId(query.userId, query.statuses, query.playType, query.ownedOnly, query.limit)
        if (limited.isEmpty()) return emptyList()

        val tournamentUsers = tournamentUserRepository.findByTournamentIds(limited.map { it.getId() })
        val userIds =
            tournamentUsers
                .map { it.userId }
                .toSet()
        val profileImageByUserId =
            userRepository
                .findByIds(userIds)
                .associate { it.id to it.profileImage }
        val profileImagesByTournamentId =
            tournamentUsers
                .groupBy { it.tournamentId }
                .mapValues { (_, users) -> users.mapNotNull { profileImageByUserId[it.userId] } }

        // 썸네일도 남은 토너먼트에 대해서만 조회한다 (잘릴 것의 아이템은 안 읽음). #1027: 클론이 사라져 모든 가시
        // 토너먼트가 자기 tournament_item 을 가진 ROOT 이므로 자기 id 로 바로 조회한다.
        val thumbnailsByTournamentId = thumbnailUrlsByTournamentId(limited)

        // "함께 담은 N"(#1062) — 그 토너먼트의 참여자 수. 참여자 프로필을 겹쳐 보여주던 자리를 숫자로 바꾼 것이라
        // 모집단도 그대로 참여자다. 클론이 사라져(#1027) 카드가 곧 그 토너먼트라, ROOT 로 되짚을 필요 없이 자기 행만 센다.
        val participantCountByTournamentId = tournamentUsers.groupingBy { it.tournamentId }.eachCount()
        // "플레이한 N"(#1062) — 플레이를 끝까지 마친 사람 수. 시작만 하고 이탈한 사람은 빠진다.
        // 영수증(그룹 결과)과 같은 기준으로 센다: completedAt 기준이고 deletedAt 무관이라, 완주한 뒤 방을 삭제한
        // 주최자도 포함된다. 위 tournamentUsers(활성 행)로 세면 그 주최자가 빠져 카드와 영수증 인원이 어긋난다.
        // 클론이 사라져 한 사람의 완주가 참여 행 하나에 담이므로 dedup 은 방어적으로만 둔다.
        val playedCountByTournamentId = tournamentUserRepository
            .findCompletedByTournamentIds(limited.map { it.getId() })
            .distinctBy { it.tournamentId to it.userId }
            .groupingBy { it.tournamentId }
            .eachCount()

        // per-user effective status(#1027) = 내 참여 행 status. 주최자·멤버·게스트가 같은 방을 각자 진행 상태로 본다 —
        // 방장이 완료해도 아직 안 끝낸 멤버에겐 IN_PROGRESS, 내가 완료했으면 COMPLETED. 쿼리의 tu.status 필터와 동일 기준.
        val myStatusByTournamentId =
            tournamentUsers
                .filter { it.userId == query.userId }
                .associate { it.tournamentId to it.status }

        return limited.map { tournament ->
            val effectiveStatus = myStatusByTournamentId[tournament.getId()] ?: tournament.status
            TournamentSummaryResult.of(
                tournament = tournament,
                participantProfileImages = profileImagesByTournamentId[tournament.getId()] ?: emptyList(),
                participantCount = participantCountByTournamentId[tournament.getId()] ?: 0,
                playedCount = playedCountByTournamentId[tournament.getId()] ?: 0,
                thumbnailUrls = thumbnailsByTournamentId[tournament.getId()] ?: emptyList(),
                effectiveStatus = effectiveStatus,
            )
        }
    }

    // 토너먼트별 대표 썸네일(최근 등록 아이템 중 이미지 있는 것 최대 2장). 카드가 READY 인 값의 이미지만 쓴다
    private fun thumbnailUrlsByTournamentId(tournaments: List<Tournament>): Map<Long, List<String>> {
        if (tournaments.isEmpty()) return emptyMap()
        val items = tournamentItemRepository.findAllByTournamentIds(tournaments.map { it.getId() })
        if (items.isEmpty()) return emptyMap()
        val tournamentById = tournaments.associateBy { it.getId() }
        val cardById = cardsOf(items) { tournamentById.getValue(it.tournamentId) }
        return items
            .groupBy { it.tournamentId }
            .mapValues { (_, tournamentItems) ->
                TournamentThumbnails.select(
                    tournamentItems.map {
                        val card = it.cardIn(cardById)
                        TournamentThumbnails.Candidate(
                            recency = it.getId(),
                            imageUrl = card.display?.imageUrl?.takeIf { card.isReady() },
                        )
                    },
                )
            }
    }

    @Transactional
    fun recordMatch(command: RecordMatchCommand): RecordMatchResult {
        val requested =
            tournamentRepository.findTournamentByIdForUpdate(command.tournamentId)
                ?: throw TournamentException.notFoundTournament()
        // 클론 id 로 와도 ROOT 로 해소한다(#1027) — 모든 참여·플레이·히스토리가 ROOT 기준이다.
        val tournament = rootForUpdate(requested)
        val rootId = tournament.getId()
        // 진행 중 검사는 "새 매치를 기록해도 되나" 를 묻는 것이라 멱등 판정 뒤로 미룬다 —
        // 결승을 기록하면 그 사람의 참여 행이 즉시 COMPLETED 로 바뀌므로, 여기서 먼저 막으면
        // 가장 흔한 재시도(결승 응답을 못 받고 재전송)만 멱등에서 빠진다.
        // #1027: 멤버·게스트도 자기 ROOT 참여 행으로 플레이하므로 "오너만" 가드는 사라졌다.
        val tournamentUser =
            tournamentUserRepository.findByTournamentIdAndUserId(rootId, command.userId)
                ?: throw TournamentException.forbiddenTournament()
        if (command.selectedTournamentItemId != command.firstTournamentItemId &&
            command.selectedTournamentItemId != command.secondTournamentItemId
        ) {
            throw TournamentException.invalidWinner()
        }

        val allTournamentItems = tournamentItemsOf(tournament)
        val tournamentItemIds = allTournamentItems.map { it.getId() }.toSet()
        if (command.firstTournamentItemId !in tournamentItemIds ||
            command.secondTournamentItemId !in tournamentItemIds
        ) {
            throw TournamentException.invalidTournamentItem()
        }

        // 본인 history만 사용 — 다른 참여자의 매치는 본인 진행에 영향을 주지 않는다.
        val histories =
            tournamentRepository.findHistoriesByTournamentIdAndTournamentUserId(
                rootId,
                tournamentUser.getId(),
            )
        val cardById = cardsOf(tournament, allTournamentItems)

        // 멱등(#683): 같은 조합이 이미 기록됐으면 재전송·뒤로가기로 인한 재시도다.
        // 이미 기록된 매치의 패자는 아래 탈락 집합에 들어 있으므로, 탈락 검사보다 먼저 판정해야
        // 정상 재시도가 409 ELIMINATED 로 오인되지 않는다.
        histories
            .firstOrNull { h ->
                RoundBracket
                    .MatchPair(h.firstTournamentItemId, h.secondTournamentItemId)
                    .isSamePair(command.firstTournamentItemId, command.secondTournamentItemId)
            }?.let { recorded ->
                // 결과를 뒤집으려는 시도는 멱등이 아니다.
                if (recorded.selectedTournamentItemId != command.selectedTournamentItemId) {
                    throw TournamentException.matchAlreadyRecorded()
                }
                // 결승을 재전송한 경우 본인 참여 행은 이미 COMPLETED 다(#1027) — 최초 응답과 같은 순위 결과를
                // 재구성해 돌려준다. 그러지 않으면 클라이언트가 최종 순위를 못 받고, 방금 선택을 마친 사용자에게
                // "토너먼트가 진행 중일 때만 할 수 있어요" 가 뜬다.
                if (tournamentUser.isCompleted()) {
                    return RecordMatchResult(
                        nextMatch = null,
                        completed =
                            buildCompleted(
                                tournament,
                                histories,
                                computeGroupFlags(tournament),
                                tournamentUser.getId() == tournament.ownerTournamentUserId,
                                canAddItemForTournament(tournament, command.userId),
                            ),
                    )
                }
                // 그 매치가 속한 라운드로 다음 매치를 다시 파생한다. 라운드가 이미 끝났으면 null 이 나오고,
                // 클라이언트는 현행대로 GET 을 다시 불러 다음 라운드를 받는다.
                return RecordMatchResult(
                    nextMatch =
                        nextMatchOf(
                            allTournamentItems,
                            cardById,
                            histories,
                            recorded.currentRound,
                            tournamentUser.getId(),
                        ),
                    completed = null,
                )
            }

        // 재시도가 아닌 새 매치 기록이므로 여기서부터는 본인 참여 행이 진행 중이어야 한다(#1027).
        // PENDING(아직 시작 안 함)·COMPLETED(이미 완료) 모두 여기서 걸린다.
        if (!tournamentUser.isPlaying()) throw TournamentException.notInProgressTournament()

        val eliminatedItemIds = histories.map { it.loser() }.toSet()
        if (command.firstTournamentItemId in eliminatedItemIds || command.secondTournamentItemId in eliminatedItemIds) {
            throw TournamentException.eliminatedTournamentItem()
        }
        val expectedRound = computeExpectedRound(tournamentItemIds.size, histories)
        if (command.currentRound != expectedRound) throw TournamentException.invalidCurrentRound()

        // 브래킷 무결성(#683): 소속·미탈락·라운드만 보던 기존 검증은 클라가 임의 조합([0]vs[3])을 보내도 통과했다.
        // 서버가 파생한 페어 집합에 없는 조합은 거부한다. 단 진행 순서는 검증하지 않는다 —
        // 라운드 내 매치는 서로 독립이라 순서가 최종 결과를 바꾸지 않고, 강제하면 열린 탭·재전송에서 오탐 400 만 는다.
        val bracket = deriveBracket(allTournamentItems, cardById, histories, expectedRound, tournamentUser.getId())
        if (!bracket.contains(command.firstTournamentItemId, command.secondTournamentItemId)) {
            throw TournamentException.invalidMatchPair()
        }

        val newHistory =
            TournamentHistory(
                tournamentId = rootId,
                tournamentUserId = tournamentUser.getId(),
                currentRound = command.currentRound,
                firstTournamentItemId = command.firstTournamentItemId,
                secondTournamentItemId = command.secondTournamentItemId,
                selectedTournamentItemId = command.selectedTournamentItemId,
            )
        tournamentRepository.saveHistory(newHistory)

        if (!tournament.isFinalRound(command.currentRound)) {
            return RecordMatchResult(
                nextMatch =
                    bracket
                        .firstUnplayed(playedPairsIn(histories + newHistory, command.currentRound))
                        ?.let { toMatchDetail(it, allTournamentItems, cardById) },
                completed = null,
            )
        }

        // #1027: 최종 라운드 완료는 참여 행에만 기록한다 — 정의 상태(tournament.status)는 그대로 두어 다른
        // 참여자가 계속 자기 판을 진행할 수 있다(과거엔 클론이 완료되며 tournament.complete 했다).
        tournamentUser.complete()
        tournamentUserRepository.save(tournamentUser)
        val isOwner = tournamentUser.getId() == tournament.ownerTournamentUserId

        // 완료 알림 발행(#473). 주최자 본인 완료 → 참여자에게 "결과 나왔어요"(ResultReady),
        // 멤버·게스트 완료 → ROOT 주최자에게 "완료했어요"(Completed). 이벤트는 항상 ROOT id 를 싣는다.
        if (isOwner) {
            eventPublisher.publishEvent(TournamentResultReady(rootTournamentId = rootId, actorId = command.userId))
        } else {
            eventPublisher.publishEvent(TournamentCompleted(rootTournamentId = rootId, actorId = command.userId))
        }

        return RecordMatchResult(
            nextMatch = null,
            completed =
                buildCompleted(
                    tournament,
                    histories + newHistory,
                    computeGroupFlags(tournament),
                    isOwner,
                    canAddItemForTournament(tournament, command.userId),
                ),
        )
    }

    private data class GroupFlags(
        val hasGroupResult: Boolean,
        val isGroupTournament: Boolean,
    )

    // 그룹 결과 관련 두 플래그를 한 번에 구한다(#1027). 클론이 사라져 참여자·완료자를 ROOT 참여 행에서 바로 센다.
    //   hasGroupResult    : 완료한 고유 사용자 수 >= 2 → 그룹 결과 "조회 가능"(progressive gate, core#456).
    //   isGroupTournament : 참여한 고유 사용자 수 >= 2 → "소셜(그룹) 토너먼트 여부"(완료 무관, core#370 원래 정의).
    // 배너 "노출"은 isGroupTournament 로, "활성/비활성"은 hasGroupResult 로 가른다 — 첫 완주자가 누구든 새로고침 없이
    // 배너를 본다(#975). 완료자는 completedAt 기준(deletedAt 무관)이라, 자기 판을 완료한 뒤 방을 삭제한 주최자도 반영된다.
    // 호출부가 이미 ROOT 로 해소한 tournament 를 넘기므로 getId() 가 곧 rootId 다.
    private fun computeGroupFlags(tournament: Tournament): GroupFlags {
        val rootId = tournament.getId()
        val active = tournamentUserRepository.findByTournamentId(rootId)
        val completed = tournamentUserRepository.findCompletedByTournamentId(rootId)
        val participantUserIds = (active.map { it.userId } + completed.map { it.userId }).toSet()
        val completedUserIds = completed.map { it.userId }.toSet()
        return GroupFlags(
            hasGroupResult = completedUserIds.size >= 2,
            isGroupTournament = participantUserIds.size >= 2,
        )
    }

    // 아이템 담기 허용(#1027) — 클론이 사라져 "ROOT 참여 행 보유" 가 곧 "이 토너먼트의 정식 참여자" 다.
    // 주최자·소셜 멤버·플레이링크 게스트 모두 ROOT 참여 행을 가지므로 참여자면 담기를 허용한다(과거 플레이링크
    // 클론만 false 였던 구분은 클론이 사라지며 소멸 — 관련 클라 계약 정리는 Phase 4). 호출부는 이미 ROOT 로 해소한다.
    private fun canAddItemForTournament(
        tournament: Tournament,
        userId: UUID,
    ): Boolean = tournamentUserRepository.findByTournamentIdAndUserId(tournament.getId(), userId)?.let { true } ?: false

    private fun buildCompleted(
        tournament: Tournament,
        histories: List<TournamentHistory>,
        groupFlags: GroupFlags,
        isOwner: Boolean,
        canAddItem: Boolean,
    ): TournamentDetailResult.Completed {
        val rankedPairs = computeRanking(histories)
        val tournamentItemById =
            tournamentItemRepository
                .findByIds(rankedPairs.map { it.first })
                .associateBy { it.getId() }
        val cardById = cardsOf(tournament, tournamentItemById.values)
        return TournamentDetailResult.Completed(
            tournamentId = tournament.getId(),
            name = tournament.name,
            result =
                rankedPairs.map { (tournamentItemId, rank) ->
                    val tournamentItem = tournamentItemById.getValue(tournamentItemId)
                    val snapshot = tournamentItem.requireValue(cardById)
                    RankedItemResult(
                        rank = rank,
                        tournamentItemId = tournamentItemId,
                        itemId = snapshot.itemId,
                        name = snapshot.name,
                        price = snapshot.price,
                        originalPrice = snapshot.originalPrice,
                        discountRate = snapshot.discountRate,
                        currency = snapshot.currency,
                        imageUrl = snapshot.imageUrl,
                    )
                },
            hasGroupResult = groupFlags.hasGroupResult,
            isGroupTournament = groupFlags.isGroupTournament,
            isOwner = isOwner,
            // #1027: 클론이 사라져 API 관점의 토너먼트는 항상 ROOT 다.
            isRoot = true,
            canAddItem = canAddItem,
            playLinkExpiresAt = tournament.playLinkExpiresAt,
            sourceTournamentId = null,
        )
    }

    @Transactional
    fun deleteTournament(command: DeleteTournamentCommand) {
        val requested =
            tournamentRepository.findTournamentByIdForUpdate(command.tournamentId)
                ?: throw TournamentException.notFoundTournament()
        val tournament = rootForUpdate(requested)
        val tournamentUser =
            tournamentUserRepository.findByTournamentIdAndUserId(tournament.getId(), command.userId)
                ?: throw TournamentException.forbiddenTournament()
        if (tournamentUser.getId() != tournament.ownerTournamentUserId) throw TournamentException.forbiddenTournament()
        // #1027: 삭제 가부는 전역 status 가 아니라 주최자 참여 행 status 로 판정한다(주최자가 자기 판을 어디까지 했나).
        when (tournamentUser.status) {
            TournamentStatus.PENDING -> {
                // 아직 아무도 플레이하지 않은 구성 단계 — 전체 cascade 삭제한다.
                tournamentItemRepository.softDeleteAllByTournamentId(tournament.getId())
                tournamentUserRepository.softDeleteAllByTournamentId(tournament.getId())
                tournamentRepository.softDeleteTournament(tournament.getId())
            }
            TournamentStatus.IN_PROGRESS -> throw TournamentException.inProgressTournamentCannotBeDeleted()
            TournamentStatus.COMPLETED -> {
                // 주최자가 자기 판을 완료한 뒤 삭제: 주최자 TU 만 제거하고 플레이 링크를 무효화한다.
                // 토너먼트·히스토리·다른 참여자 행은 유지되어 그들이 계속 접근 가능하고 그룹 결과에서도 주최자 내역이 보존된다.
                tournamentUserRepository.softDeleteByTournamentIdAndUserId(tournament.getId(), command.userId)
                tournament.expirePlayLink()
            }
        }
    }

    @Transactional
    fun updateInviteExpiry(command: UpdateInviteExpiryCommand): LocalDateTime {
        val now = LocalDateTime.now()
        require(!command.newExpiresAt.isAfter(now.plusHours(24))) { "초대 마감 시각은 24시간 이내여야 합니다" }
        val tournament =
            tournamentRepository.findTournamentByIdForUpdate(command.tournamentId)
                ?: throw TournamentException.notFoundTournament()
        val tournamentUser =
            tournamentUserRepository.findByTournamentIdAndUserId(command.tournamentId, command.userId)
                ?: throw TournamentException.forbiddenTournament()
        if (tournamentUser.getId() != tournament.ownerTournamentUserId) throw TournamentException.forbiddenTournament()
        if (!tournament.isPending()) throw TournamentException.notPendingTournament()
        tournament.updateInviteExpiry(command.newExpiresAt)
        return command.newExpiresAt
    }

    // userId 는 optional — preview 는 permitAll 이라 미인증(토큰 없음)이면 null 로 들어온다.
    // 토큰이 있으면 그 유저의 참여 여부(joined)를 계산하고, 없으면 알 수 없으므로 false.
    @Transactional(readOnly = true)
    fun getInvitePreview(query: GetInvitePreviewQuery): TournamentInvitePreviewResult {
        val tournament =
            tournamentRepository.findTournamentById(query.tournamentId)
                ?: throw TournamentException.notFoundTournament()
        tournament.checkJoinable(null)
        val itemCount = tournamentItemRepository.countByTournamentId(query.tournamentId)
        val participantCount = tournamentUserRepository.countByTournamentId(query.tournamentId)
        val joined = query.userId?.let { tournamentUserRepository.existsByTournamentIdAndUserId(query.tournamentId, it) } ?: false
        return TournamentInvitePreviewResult(
            tournamentId = query.tournamentId,
            tournamentName = tournament.name,
            itemCount = itemCount,
            participantCount = participantCount,
            joined = joined,
        )
    }

    @Transactional(readOnly = true)
    fun getInvitePreviewByCode(query: GetInvitePreviewByCodeQuery): TournamentInvitePreviewResult {
        val tournament =
            tournamentRepository.findTournamentByInviteCode(query.code)
                ?: throw TournamentException.invalidInviteCode()
        // 코드 하나가 상태에 따라 다른 문을 연다(#1013). 대기실이면 합류, 주최자가 완주했으면 플레이
        // 생성이다. 그래서 미리보기도 상태별로 게이트가 갈린다 - 예전엔 checkJoinable(null) 하나라
        // 완주한 토너먼트가 409 로 막혀, 코드로 들어온 사람이 무엇을 보게 될지 미리 볼 수 없었다.
        //
        // 입장 게이트(createFromPlayCode)와 같은 조건을 써야 "보이는데 못 들어가는" 어긋남이 안 생긴다.
        if (isOwnerCompleted(tournament)) {
            tournament.playLinkExpiresAt ?: throw TournamentException.playLinkNotCreated()
            if (!tournament.isPlayLinkValid()) throw TournamentException.playLinkExpired()
        } else {
            tournament.checkJoinable(null)
        }
        val itemCount = tournamentItemRepository.countByTournamentId(tournament.getId())
        val participantCount = tournamentUserRepository.countByTournamentId(tournament.getId())
        val joined =
            query.userId?.let { tournamentUserRepository.existsByTournamentIdAndUserId(tournament.getId(), it) } ?: false
        return TournamentInvitePreviewResult(
            tournamentId = tournament.getId(),
            tournamentName = tournament.name,
            itemCount = itemCount,
            participantCount = participantCount,
            joined = joined,
        )
    }

    @Transactional
    fun createPlayLink(command: CreatePlayLinkCommand): LocalDateTime {
        val requested =
            tournamentRepository.findTournamentByIdForUpdate(command.tournamentId)
                ?: throw TournamentException.notFoundTournament()
        val tournament = rootForUpdate(requested)
        val tournamentUser =
            tournamentUserRepository.findByTournamentIdAndUserId(tournament.getId(), command.userId)
                ?: throw TournamentException.forbiddenTournament()
        if (tournamentUser.getId() != tournament.ownerTournamentUserId) throw TournamentException.forbiddenTournament()
        // #1027: "완료" 는 전역 status 가 아니라 주최자 참여 행으로 판정한다 — 주최자가 자기 판을 완주해야 공유 가능.
        if (!tournamentUser.isCompleted()) throw TournamentException.notCompletedTournament()
        // 멱등(#980) — 유효한 링크가 있으면 그 값을 그대로 돌려준다(연장하지 않는다: 공유 버튼을 다시 누른
        // 것만으로 노출 기간이 늘면 주최자가 의도하지 않은 노출이 생긴다). 없거나(최초) 만료됐으면 새로 발급한다.
        // 종전엔 "값이 있으면 무조건 거부" 라 만료된 뒤에는 영구히 재발급이 안 됐다 — 유효기간이 링크를 죽이는
        // 데만 쓰이고 되살리는 데는 안 쓰였다. 주최자 탈퇴로 무효화된 경우는 이 지점에 닿지 않는다: softDelete
        // 가 주최자 TournamentUser 행을 지우므로 위 findByTournamentIdAndUserId 가 못 찾아 forbiddenTournament
        // 로 먼저 걸린다(findByTournamentIdAndUserIdAndDeletedAtIsNull 위임, 실측 확인).
        if (tournament.isPlayLinkValid()) return requireNotNull(tournament.playLinkExpiresAt)
        val expiresAt =
            LocalDateTime
                .now()
                .plusDays(PLAY_LINK_DURATION_DAYS)
        tournament.createPlayLink(expiresAt)
        return expiresAt
    }

    @Transactional(readOnly = true)
    fun getPlayLinkInfo(tournamentId: Long): PlayLinkInfoResult {
        val tournament =
            tournamentRepository.findTournamentById(tournamentId)
                ?: throw TournamentException.notFoundTournament()
        val expiresAt = tournament.playLinkExpiresAt ?: throw TournamentException.playLinkNotCreated()
        if (!tournament.isPlayLinkValid()) throw TournamentException.playLinkExpired()
        val itemCount = tournamentItemRepository.countByTournamentId(tournamentId)
        return PlayLinkInfoResult(
            sourceTournamentId = tournamentId,
            tournamentName = tournament.name,
            itemCount = itemCount,
            playLinkExpiresAt = expiresAt,
        )
    }

    // create 와 달리 회원 게이트를 두지 않는다(#339) — 여기서 만들어지는 것은 참여 행 하나뿐이고, 참여 행은
    // 추출·LLM 비용을 만들 수 없다. 플레이 링크로 들어와 바로 플레이하는 것은 게스트의 핵심 시나리오라,
    // 비용이 0 인 이 경로까지 회원 전용으로 만들지 않는다.
    // #1027: 클론을 만들지 않고 ROOT 에 참여 행을 붙인다(get-or-create). 반환 id 는 항상 ROOT — 이후 start·플레이는
    // 그 ROOT id 로 진행된다. 이미 참여 중이면(멤버·재진입 게스트) 그 ROOT id 를 그대로 돌려 "이어서 진행하기".
    @Transactional
    fun createFromPlayLink(command: CreateFromPlayLinkCommand): Long {
        val requested =
            tournamentRepository.findTournamentByIdForUpdate(command.sourceTournamentId)
                ?: throw TournamentException.notFoundTournament()
        // 방어적: 클론 id 로 와도 ROOT 로 해소한다(플레이링크는 원래 ROOT/source id 를 쓴다).
        val root = rootForUpdate(requested)

        // 이미 참여 행이 있으면(초대 멤버·재진입 게스트) 그 ROOT id 로 이어서 진행한다. 링크 만료와 무관하게 돌려준다.
        tournamentUserRepository.findByTournamentIdAndUserId(root.getId(), command.userId)?.let { return root.getId() }

        // 신규 참여 생성 경로에서만 플레이링크 유효성을 검증한다.
        root.playLinkExpiresAt ?: throw TournamentException.playLinkNotCreated()
        if (!root.isPlayLinkValid()) throw TournamentException.playLinkExpired()

        return joinAsPlayer(root.getId(), command.userId)
    }

    // 완료된 토너먼트에 **코드로** 입장한다(#1013).
    //
    // 링크 경로(createFromPlayLink)와 같은 일을 하고 주소만 다르다. 코드는 생성 시점에 발급돼
    // 바뀌지 않으므로 새 컬럼도 새 발급도 필요 없고, uk_tournaments_active_invite_code 가 활성
    // 토너먼트 전체에서 코드 유일성을 보장하므로 "코드 하나가 토너먼트 하나를 가리킨다" 가 이미
    // 성립한다(삭제행은 generated 컬럼이 NULL 이라 코드가 재활용된다).
    //
    // create 와 달리 회원 게이트를 두지 않는다 - 여기서 만들어지는 것은 참여 행이고, 참여자는
    // 아이템 추가가 막혀 있어 추출·LLM 비용을 만들 수 없다(링크 경로와 같은 판단).
    @Transactional
    fun createFromPlayCode(command: CreateFromPlayCodeCommand): Long {
        val tournament =
            tournamentRepository.findTournamentByInviteCode(command.code)
                ?: throw TournamentException.invalidInviteCode()
        val root = tournamentRepository.findTournamentByIdForUpdate(tournament.getId())
            ?: throw TournamentException.notFoundTournament()

        // 이미 참여 행이 있으면 그대로 이어서 진행한다. 링크 경로와 같은 재진입 동작이다.
        tournamentUserRepository.findByTournamentIdAndUserId(root.getId(), command.userId)?.let { return root.getId() }

        // 상태가 게이트를 정한다. 아직 공유할 단계가 아니면 초대 합류 경로(join)를 쓰라는 뜻으로
        // 막는다 - 그쪽은 정원·중복 검사와 발행 이벤트가 다르다.
        //
        // **"완료" 는 전역 status 가 아니라 주최자 참여 행으로 판정한다(#1027 Phase 3).** 진행 상태가
        // 참여 행으로 옮겨져 tournaments.status 는 더 이상 주최자의 완주를 뜻하지 않는다.
        // createPlayLink 가 공유 가능 여부를 판정하는 기준과 같아야, "링크는 만들어졌는데 코드로는
        // 아직 못 들어가는" 어긋남이 안 생긴다.
        if (!isOwnerCompleted(root)) throw TournamentException.notCompletedTournament()
        root.playLinkExpiresAt ?: throw TournamentException.playLinkNotCreated()
        if (!root.isPlayLinkValid()) throw TournamentException.playLinkExpired()

        return joinAsPlayer(root.getId(), command.userId)
    }

    // 주최자가 자기 판을 완주했는지 — 곧 "공유 가능한 상태인지" 다.
    //
    // **전역 status 로 판정하지 않는다(#1027 Phase 3).** 진행 상태가 참여 행으로 옮겨져
    // tournaments.status 는 더 이상 주최자의 완주를 뜻하지 않는다. createPlayLink 가 쓰는 기준과
    // 같은 것을 써야 "링크는 만들어졌는데 코드로는 못 들어가는" 어긋남이 안 생긴다.
    private fun isOwnerCompleted(tournament: Tournament): Boolean =
        tournamentUserRepository
            .findByIds(setOf(tournament.ownerTournamentUserId))
            .firstOrNull()
            ?.isCompleted() ?: false

    // 링크·코드가 공유하는 참여 행 생성. 두 경로가 같은 일을 하므로 정원 검사와 알림도 같아야 한다.
    //
    // **정원을 링크 경로에도 건다(#1013).** 예전엔 초대 합류만 8명 제한이고 플레이 링크는 무제한이라,
    // 코드 경로만 막으면 "코드로는 막히는데 링크를 달라고 하면 들어가지는" 상태가 되어 제한이 이름뿐이
    // 된다. 같은 동작이므로 주소와 무관하게 같은 제한을 건다.
    //
    // 실측상 기존 사용은 깨지지 않는다 - 공유된 토너먼트 37개의 입장자가 최대 4명이었다.
    private fun joinAsPlayer(
        rootId: Long,
        userId: UUID,
    ): Long {
        if (tournamentUserRepository.countByTournamentId(rootId) >= TOURNAMENT_MAX_PARTICIPANT_COUNT) {
            throw TournamentException.participantLimitExceeded()
        }
        // 참여 행은 PENDING 으로 붙인다 — 이후 start(startAsMember)가 플레이 시작으로 전이한다.
        tournamentUserRepository.save(TournamentUser(rootId, userId, participantNicknameFor(rootId, userId)))
        // 새로 참여해 플레이를 시작한 사실을 ROOT 주최자에게 알린다(#473). 신규 생성 분기에서만 발행한다.
        eventPublisher.publishEvent(TournamentPlayedFromLink(rootTournamentId = rootId, actorId = userId))
        return rootId
    }

    @Transactional(readOnly = true)
    fun getGroupResult(query: GetGroupResultQuery): GroupResult {
        val requested =
            tournamentRepository.findTournamentById(query.tournamentId)
                ?: throw TournamentException.notFoundTournament()
        // 클론 id 로 와도 ROOT 로 해소한다(#1027). 클라이언트는 sourceTournamentId ?? URL_id 로 호출하는데,
        // Phase 3 이후 sourceTournamentId 가 null 이라 URL_id(클론일 수 있음)로 올 수 있어 여기서 흡수한다.
        val tournament = rootOf(requested)
        val rootId = tournament.getId()

        // 참여자만 조회 가능(주최자·멤버·게스트 모두 ROOT 참여 행 보유). 삭제한 주최자는 활성 행이 없어 여기서 막힌다.
        val requesterTU =
            tournamentUserRepository.findByTournamentIdAndUserId(rootId, query.userId)
                ?: throw TournamentException.forbiddenTournament()

        // Progressive gate: 본인 판이 완료됐고 전체 완료 인원 ≥2 일 때만 조회 가능. 완료자는 completedAt 기준
        // (deletedAt 무관)이라 완료 후 방을 삭제한 주최자도 완료 인원·plays 에 포함된다.
        val completedTUs = tournamentUserRepository.findCompletedByTournamentId(rootId)
        val completedUserIds = completedTUs.map { it.userId }.toSet()
        if (!requesterTU.isCompleted() || completedUserIds.size < 2) {
            throw TournamentException.groupResultNotAvailable()
        }

        // "play" = 한 참여자의 완료된 진행. 히스토리는 (rootId, tuId)에 있다. 같은 사용자 중복 없게 dedup.
        val plays = completedTUs.distinctBy { it.userId }
        val userById =
            userRepository
                .findByIds(plays.map { it.userId }.toSet())
                .associateBy { it.id }
        // 표시명: 참여 TU 닉네임 우선(#1018), NULL(레거시)이면 프로필 폴백. findByTournamentId(활성 TU)는 아직 완료
        // 안 한 참여자를, completedTUs(deletedAt 무관)는 삭제한 완료 주최자를 커버한다 — 둘을 합쳐 스냅샷 닉을 보존한다.
        val rootTUs = tournamentUserRepository.findByTournamentId(rootId) + completedTUs
        val nicknameByUserId = rootTUs.associate { it.userId to it.nickname }
        // 주최자 배지(#1062). TU id 가 아니라 userId 로 풀어 두면 참여 행이 어떻게 잡히든 같은 사람을 가리킨다.
        // 주최자 TU 를 못 찾으면(삭제된 주최자가 완주도 안 한 경우) 아무에게도 배지를 안 단다. 배지는 부가 표시라
        // 500 으로 결과 전체를 막는 것보다 조용히 빠지는 편이 낫다.
        val ownerUserId = rootTUs.firstOrNull { it.getId() == tournament.ownerTournamentUserId }?.userId

        // "선택자" = 해당 아이템을 자신의 1위(우승)로 고른 참여자
        // itemId 단위로 집계하고 정렬 후 그룹 rank 를 부여한다.
        val winnersByItemId = mutableMapOf<Long, MutableList<ParticipantSummaryResult>>()
        val referenceItemsById: MutableMap<Long, RankedItemResult> = mutableMapOf()

        val allHistories = tournamentRepository.findHistoriesByTournamentIds(listOf(rootId))
        val allTournamentItemIds =
            allHistories.map { it.firstTournamentItemId } +
                allHistories.map { it.secondTournamentItemId }
        val tItemById = tournamentItemRepository.findByIds(allTournamentItemIds).associateBy { it.getId() }
        val cardById = cardsOf(tournament, tItemById.values)
        // 각 참여자의 히스토리는 tournamentUserId 로 분리한다(모두 rootId 소속) — O(1) 조회.
        val historiesByTuId = allHistories.groupBy { it.tournamentUserId }

        for (play in plays) {
            val playHistories = historiesByTuId[play.getId()].orEmpty()
            val ranked = runCatching { computeRanking(playHistories) }.getOrNull() ?: continue
            val user = userById[play.userId] ?: continue
            val participant =
                ParticipantSummaryResult(
                    userId = user.id,
                    nickname = nicknameByUserId[play.userId] ?: user.nickname,
                    profileImage = user.profileImage,
                    isWithdrawn = !user.isActive(),
                    isHost = user.id == ownerUserId,
                )

            for ((tournamentItemId, rank) in ranked) {
                // tItem 누락은 삭제된 출전 아이템이 history 에 남은 정상 경우라 건너뛴다. 그러나 tItem 이 살아있으면
                // 값은 불변식상 반드시 있어야 한다 — 없으면 continue 로 삼키지 않고 fail-fast 로 터뜨려, 부분 집계된
                // 랭킹이 200 으로 새어 나가는 것을 막는다.
                val tItem = tItemById[tournamentItemId] ?: continue
                val snapshot = tItem.requireValue(cardById)
                // 우승 아이템(rank==1)을 고른 참여자만 집계 — 참여자마다 같은 아이템의 rank 가 다를 수 있으므로
                // RankKey 로 묶으면 누락이 생긴다. itemId 기준으로 1위 선택자만 모은다.
                if (rank == 1) {
                    winnersByItemId.getOrPut(snapshot.itemId) { mutableListOf() }.add(participant)
                }
                // 모든 play 가 ROOT 의 tournamentItemId 를 공유하므로, 첫 번째로 처리되는 play 의 값으로 고정한다.
                // rank 는 이후 정렬 순위로 재계산되므로 여기서는 0 으로 채운다.
                referenceItemsById.putIfAbsent(
                    snapshot.itemId,
                    RankedItemResult(
                        rank = 0,
                        tournamentItemId = tournamentItemId,
                        itemId = snapshot.itemId,
                        name = snapshot.name,
                        price = snapshot.price,
                        originalPrice = snapshot.originalPrice,
                        discountRate = snapshot.discountRate,
                        currency = snapshot.currency,
                        imageUrl = snapshot.imageUrl,
                    ),
                )
            }
        }

        val items =
            referenceItemsById.values
                .sortedByDescending { winnersByItemId[it.itemId]?.size ?: 0 }
                .mapIndexed { idx, ref ->
                    GroupItemResult(
                        rank = idx + 1,
                        itemId = ref.itemId,
                        name = ref.name,
                        price = ref.price,
                        originalPrice = ref.originalPrice,
                        discountRate = ref.discountRate,
                        currency = ref.currency,
                        imageUrl = ref.imageUrl,
                        chosenBy = winnersByItemId[ref.itemId] ?: emptyList(),
                    )
                }
        val result = GroupResult(items = items)
        // 게스트에게는 다른 참여자의 신원을 지워 내린다(#1060) — 클라가 정상 값을 받아 가리는 게 아니라 서버가
        // 애초에 물음표 값을 내려야, 응답을 직접 뜯어봐도 남이 누구인지 알 수 없다.
        // 판정을 `== MEMBER` 로 두어(부정형이 아니라) identity 종류가 늘어도 기본이 "가린다" 쪽에 남게 한다.
        // users 행 없는 인증 유저(requireMember 가 허용하는 레거시 창)도 회원임을 증명하지 못하므로 마스킹 대상이다.
        val requesterIsMember = userById[query.userId]?.identityType == IdentityType.MEMBER
        if (requesterIsMember) return result
        return result.maskedFor(query.userId, defaultProfileImages.masked())
    }

    @Transactional
    fun deleteItem(command: DeleteTournamentItemCommand) {
        val tournament =
            tournamentRepository.findTournamentById(command.tournamentId)
                ?: throw TournamentException.notFoundTournament()
        tournament.checkItemsModifiable(meterRegistry)
        val tournamentItem =
            tournamentItemRepository.findById(command.tournamentItemId)
                ?: throw TournamentException.notFoundTournamentItem()
        if (tournamentItem.tournamentId != command.tournamentId) throw TournamentException.notFoundTournamentItem()

        val isItemAdder = tournamentItem.userId == command.userId
        if (!isItemAdder) {
            val isTournamentOwner =
                tournamentUserRepository
                    .findByTournamentIdAndUserId(command.tournamentId, command.userId)
                    ?.getId() == tournament.ownerTournamentUserId
            if (!isTournamentOwner) throw TournamentException.forbiddenTournament()
        }

        val deleted = tournamentItemRepository.softDeleteIfPending(command.tournamentItemId, command.tournamentId)
        if (deleted == 0) throw TournamentException.notPendingTournament()

        // 삭제로 출전 목록이 바뀌었음을 다른 참가자에게 알린다(폴링 대체) — 추가(TournamentItemAdded)와 대칭.
        // tournament_item 은 방금 soft delete 돼 핸들러가 역조회로 못 닿아 보이던 버전을 실어 상품명을 읽게 한다
        eventPublisher.publishEvent(
            TournamentItemDeleted(
                tournamentId = command.tournamentId,
                tournamentItemId = command.tournamentItemId,
                snapshotId = itemCardService.cardOf(tournamentItem.cardQuery(tournament)).display?.getId(),
                actorId = command.userId,
            ),
        )
    }

    private fun toItemDetail(
        tournamentItem: TournamentItem,
        cardById: Map<Long, ItemCard>,
    ): TournamentDetailResult.ItemDetail {
        val card = tournamentItem.cardIn(cardById)
        return TournamentDetailResult.ItemDetail(
            tournamentItemId = tournamentItem.getId(),
            itemId = card.itemId,
            userId = tournamentItem.userId,
            name = card.display?.name,
            price = card.display?.price,
            originalPrice = card.display?.originalPrice,
            discountRate = card.display?.discountRate,
            currency = card.display?.currency,
            imageUrl = card.display?.imageUrl,
            status = card.status,
        )
    }

    // 그 라운드의 브래킷(페어 구성 · 진행 순서 · 부전승)을 파생한다(#683).
    //
    // 입력은 반드시 "라운드 시작 시점 집합" 이어야 한다 — 이미 싸운 아이템이 빠진 축소된 집합으로 매번 파생하면
    // 인원 수가 달라져 부전승 대상과 진행 순서가 흔들린다. 따라서 이전 라운드들에서 탈락한 아이템만 제외하고,
    // 현재 라운드에서 진 아이템은(라운드 시작 시점엔 살아 있었으므로) 그대로 남긴다.
    private fun deriveBracket(
        allTournamentItems: List<TournamentItem>,
        cardById: Map<Long, ItemCard>,
        histories: List<TournamentHistory>,
        currentRound: Int,
        tournamentUserId: Long,
    ): RoundBracket {
        // 라운드 값은 남은 인원 수(16 -> 8 -> 4 -> 2)라 진행될수록 작아진다. 따라서 "이전 라운드" 는
        // currentRound 보다 "큰" 기록이다. != 로 두면 나중 라운드(더 작은 값)의 패자까지 빼서, 과거 라운드를
        // 재파생할 때(멱등 재시도가 recorded.currentRound 로 부른다) 인원이 줄어든 브래킷이 나온다.
        val eliminatedBeforeRound =
            histories
                .filter { it.currentRound > currentRound }
                .map { it.loser() }
                .toSet()
        val entries =
            allTournamentItems
                .filterNot { it.getId() in eliminatedBeforeRound }
                .map { RoundBracket.Entry(it.getId(), it.requireValue(cardById).price) }
        return RoundBracket.of(entries, tournamentUserId, currentRound)
    }

    // 그 라운드에서 아직 안 치른 첫 매치. 라운드가 다 끝났으면 null.
    private fun nextMatchOf(
        allTournamentItems: List<TournamentItem>,
        cardById: Map<Long, ItemCard>,
        histories: List<TournamentHistory>,
        round: Int,
        tournamentUserId: Long,
    ): TournamentDetailResult.MatchDetail? =
        deriveBracket(allTournamentItems, cardById, histories, round, tournamentUserId)
            .firstUnplayed(playedPairsIn(histories, round))
            ?.let { toMatchDetail(it, allTournamentItems, cardById) }

    // 그 라운드에서 이미 치른 매치들. 진행 순서는 검증하지 않으므로 "치렀는지" 만 본다.
    private fun playedPairsIn(
        histories: List<TournamentHistory>,
        round: Int,
    ): List<RoundBracket.MatchPair> =
        histories
            .filter { it.currentRound == round }
            .map { RoundBracket.MatchPair(it.firstTournamentItemId, it.secondTournamentItemId) }

    private fun toMatchDetail(
        pair: RoundBracket.MatchPair,
        tournamentItems: List<TournamentItem>,
        cardById: Map<Long, ItemCard>,
    ): TournamentDetailResult.MatchDetail {
        val itemById = tournamentItems.associateBy { it.getId() }

        // 페어는 방금 이 아이템 목록에서 파생됐으므로 조회가 빌 수 없다 — 비면 파생 입력이 어긋난 코드 버그다.
        fun detailOf(tournamentItemId: Long) =
            toItemDetail(
                itemById[tournamentItemId] ?: error("브래킷 페어 아이템 없음 — tournamentItemId=$tournamentItemId"),
                cardById,
            )
        return TournamentDetailResult.MatchDetail(first = detailOf(pair.first), second = detailOf(pair.second))
    }

    // 호출부는 전부 rootOf·rootForUpdate 로 ROOT 를 해소한 뒤 넘기므로, 아이템은 언제나 그 토너먼트 자신의 것이다.
    // (CLONE 이 있던 시절엔 sourceTournamentId 로 ROOT 아이템을 빌려 왔다 — #1188 에서 그 분기를 걷어냈다.)
    private fun tournamentItemsOf(tournament: Tournament): List<TournamentItem> =
        tournamentItemRepository.findAllByTournamentId(tournament.getId())

    /**
     * 출전 가능 판정의 단일 출처. 담기와 시작이 같은 질문("이 아이템들로 겨룰 수 있나")에 답하므로 한 벌만 둔다.
     *
     * 미완성을 먼저 보는 이유: 파싱 중은 기다리면 풀리지만 미완성은 사용자가 빈 값을 채워야 풀린다. 둘이 섞였을
     * 땐 행동이 필요한 쪽을 알려야 하고, 아이템별 루프에 맡기면 앞선 파싱 중이 뒤쪽 미완성을 가린다.
     */
    private fun requireEntryEligible(
        cards: Collection<ItemCard>,
        incomplete: () -> TournamentException,
        notReady: () -> TournamentException,
    ) {
        if (cards.any { it.isIncomplete() }) throw incomplete()
        if (cards.any { !it.isReady() }) throw notReady()
    }

    private fun cardsOf(
        tournament: Tournament,
        tournamentItems: Collection<TournamentItem>,
    ): Map<Long, ItemCard> = cardsOf(tournamentItems) { tournament }

    private fun lockedCardsOf(
        tournament: Tournament,
        tournamentItems: Collection<TournamentItem>,
    ): Map<Long, ItemCard> = cardsOf(tournamentItems, itemCardService::lockedCardsOf) { tournament }

    // 키는 tournament_item id. 시작 전엔 지금 보이는 값, 시작 후엔 시작 시각 기준 값이다
    private fun cardsOf(
        tournamentItems: Collection<TournamentItem>,
        load: (Collection<CardQuery>) -> Map<CardQuery, ItemCard> = itemCardService::cardsOf,
        tournamentOf: (TournamentItem) -> Tournament,
    ): Map<Long, ItemCard> {
        val queryById = tournamentItems.associate { it.getId() to it.cardQuery(tournamentOf(it)) }
        val cards = load(queryById.values)
        return queryById.mapValues { (_, query) -> cards.getValue(query) }
    }

    private fun TournamentItem.cardIn(cardById: Map<Long, ItemCard>): ItemCard =
        cardById[getId()] ?: error("카드 없음 — tournamentItemId=${getId()}")

    // 시작한 토너먼트의 출전은 모두 READY 라 값이 있다. 없으면 시작 게이트가 깨진 코드 버그다
    private fun TournamentItem.requireValue(cardById: Map<Long, ItemCard>): ItemSnapshot =
        cardIn(cardById).display ?: error("출전 값 없음 — tournamentItemId=${getId()}")

    // 요청자 소유 위시로만 찾아 남의 메모는 내려갈 수 없다
    private fun wishMemoOf(
        itemId: Long,
        userId: UUID,
    ): String? {
        val wish = wishRepository.findByItemIdsAndUserId(listOf(itemId), userId).firstOrNull() ?: return null
        return wishMemoRepository.findCurrentByWishId(wish.getId())?.content
    }

    private fun computeRanking(histories: List<TournamentHistory>): List<Pair<Long, Int>> {
        val finalMatch =
            histories.find { it.currentRound == Tournament.FINAL_ROUND_SIZE }
                ?: error(
                    "결승 기록 없음 — tournamentId=${histories.firstOrNull()?.tournamentId}, tournamentUserId=${histories.firstOrNull()?.tournamentUserId}",
                )
        val semiRound =
            histories
                .filter { it.currentRound > Tournament.FINAL_ROUND_SIZE }
                .minByOrNull { it.currentRound }
                ?.currentRound
        val semiLosers =
            semiRound
                ?.let { round ->
                    histories
                        .filter { it.currentRound == round }
                        .map { it.loser() }
                        .sorted()
                }
                ?: emptyList()
        return buildList {
            add(finalMatch.selectedTournamentItemId to 1)
            add(finalMatch.loser() to 2)
            semiLosers.forEachIndexed { i, id -> add(id to 3 + i) }
        }
    }

    private fun TournamentHistory.loser(): Long =
        when (selectedTournamentItemId) {
            firstTournamentItemId -> secondTournamentItemId
            secondTournamentItemId -> firstTournamentItemId
            else ->
                error(
                    "잘못된 tournament history: selectedTournamentItemId=$selectedTournamentItemId, " +
                        "firstTournamentItemId=$firstTournamentItemId, secondTournamentItemId=$secondTournamentItemId, " +
                        "tournamentId=$tournamentId",
                )
        }

    // 완료된 라운드 수를 기반으로 다음 진행해야 할 라운드를 계산한다.
    // currentPlayers = 해당 라운드 시작 시 남은 플레이어 수 = currentRound 값과 동일.
    // 매치 수는 RoundBracket 이 소유한다(2의 거듭제곱 정규화) — 브래킷 파생과 라운드 수학이 같은 공식을 써야
    // "서버가 지정한 currentMatch" 와 "서버가 기대하는 라운드" 가 어긋나지 않는다.
    // 다음 라운드 인원 = currentPlayers - matchesExpected: 승자 수(=매치 수) + 부전승 수와 같다.
    private fun computeExpectedRound(
        startRound: Int,
        histories: List<TournamentHistory>,
    ): Int {
        val countByRound =
            histories
                .groupingBy { it.currentRound }
                .eachCount()
        var currentPlayers = startRound
        while (currentPlayers >= Tournament.FINAL_ROUND_SIZE) {
            val matchesExpected = RoundBracket.matchCountOf(currentPlayers)
            val played = countByRound[currentPlayers] ?: 0
            if (played < matchesExpected) return currentPlayers
            // 결승(2명)까지 다 치렀으면 더 내려갈 라운드가 없다.
            if (currentPlayers == Tournament.FINAL_ROUND_SIZE) break
            currentPlayers -= matchesExpected
        }
        // 모든 라운드가 완료됐는데 isInProgress() 인 상태 — tournament.complete() 누락 버그
        error("모든 라운드가 완료됐는데 IN_PROGRESS 상태임 tournamentId=${histories.firstOrNull()?.tournamentId}")
    }

    // invite_code 는 랜덤 생성이라 충돌 가능성이 낮지만 0이 아니다. 활성 코드 중복을 사전 확인하고
    // 충돌 시 재시도한다. DB 레벨 unique constraint(uk_tournaments_active_invite_code)가 최후 보루.
    private fun generateUniqueInviteCode(): String {
        repeat(INVITE_CODE_MAX_ATTEMPTS) {
            val code = Tournament.generateInviteCode()
            if (!tournamentRepository.existsTournamentByInviteCode(code)) return code
        }
        error("invite_code $INVITE_CODE_MAX_ATTEMPTS 회 생성 실패 — DB 포화 또는 keyspace 고갈 가능성")
    }
}

// users 행이 없는 참여자의 표시명 폴백(#1027). 실제로는 isWithdrawn=true 라 FE 가 "유저 알수없음" 을 렌더하므로
// 이 값은 화면에 거의 노출되지 않지만, ParticipantDetail.nickname 이 non-null 이라 안전한 기본값을 둔다.
private const val UNKNOWN_PARTICIPANT_NICKNAME = "알 수 없음"

// 두 서비스(TournamentService.join, TournamentSocialPersistenceService.createGuestAndJoin)가
// 공유하는 초대 참여 검증. 링크 접근은 inviteCode=null, 코드 입력 경로는 inviteCode 포함.
internal fun Tournament.checkJoinable(inviteCode: String?) {
    if (!isPending()) throw TournamentException.notPendingTournament()
    if (!isInviteValid()) throw TournamentException.inviteExpired()
    inviteCode?.let { if (this.inviteCode != it) throw TournamentException.invalidInviteCode() }
}

// 옛 클론 id 가 아직 오는지 재려고 클론 가드에 걸린 요청을 센다(CloneRedirectMetrics)
internal fun Tournament.checkItemsAddable(meterRegistry: MeterRegistry) {
    if (!isPending()) throw TournamentException.notPendingTournament()
    if (isRoot()) return
    CloneRedirectMetrics.record(meterRegistry, CloneRedirectMetrics.KIND_ITEM_GUARD)
    throw TournamentException.clonedTournamentCannotAddItems()
}

// 클론은 원본 아이템을 이어받을 뿐 소유 행이 없어 수정·삭제가 원본을 건드린다(#977)
internal fun Tournament.checkItemsModifiable(meterRegistry: MeterRegistry) {
    if (!isRoot()) {
        CloneRedirectMetrics.record(meterRegistry, CloneRedirectMetrics.KIND_ITEM_GUARD)
        throw TournamentException.clonedTournamentCannotModifyItems()
    }
    if (!isPending()) throw TournamentException.notPendingTournament()
}
