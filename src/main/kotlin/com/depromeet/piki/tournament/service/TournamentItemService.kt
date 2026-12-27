package com.depromeet.piki.tournament.service

import com.depromeet.piki.common.ratelimit.ItemQuotaGuard
import com.depromeet.piki.common.storage.ImageStorage
import com.depromeet.piki.image.service.ImagePresignService
import com.depromeet.piki.image.service.dto.PresignedRawUploadResult
import com.depromeet.piki.item.domain.ItemErrorCode
import com.depromeet.piki.item.service.ItemRegistrar
import com.depromeet.piki.item.service.UniqueConflictRetry
import com.depromeet.piki.product.domain.ProductLink
import com.depromeet.piki.tournament.domain.TournamentException
import com.depromeet.piki.tournament.repository.TournamentRepository
import com.depromeet.piki.tournament.repository.TournamentUserRepository
import com.depromeet.piki.tournament.service.dto.AddTournamentItemFromLinkCommand
import com.depromeet.piki.tournament.service.dto.AddTournamentItemsFromWishCommand
import com.depromeet.piki.tournament.service.dto.CheckTournamentItemsAddableQuery
import com.depromeet.piki.tournament.service.dto.ConfirmTournamentImageRegistrationCommand
import com.depromeet.piki.tournament.service.dto.PresignTournamentImageUploadsCommand
import com.depromeet.piki.tournament.service.dto.RegisterTournamentLinkCommand
import com.depromeet.piki.tournament.service.dto.UpdateTournamentItemCommand
import org.springframework.stereotype.Service
import java.util.UUID

@Service
class TournamentItemService(
    private val tournamentService: TournamentService,
    private val tournamentItemPersistenceService: TournamentItemPersistenceService,
    private val imageStorage: ImageStorage,
    private val imagePresignService: ImagePresignService,
    private val tournamentRepository: TournamentRepository,
    private val tournamentUserRepository: TournamentUserRepository,
    private val itemQuotaGuard: ItemQuotaGuard,
    private val itemRegistrar: ItemRegistrar,
) {
    // 파싱 중이던 후보가 같은 상품으로 먼저 확정되면 유니크가 거부한다. 다시 실행하면 그 후보가 보여 409 다
    fun addItemsFromWish(command: AddTournamentItemsFromWishCommand): List<Long> =
        UniqueConflictRetry.once("tournament=${command.tournamentId}") { tournamentService.addItemsFromWish(command) }

    // 등록 한도는 회원인 토너먼트 오너 몫에서 깎는다(#339). 요청자 기준이면 무한 발급되는 게스트로 갈아타며 한도를 리셋할 수 있다
    private fun ownerIdOf(tournamentId: Long): UUID {
        val tournament =
            tournamentRepository.findTournamentById(tournamentId)
                ?: throw TournamentException.notFoundTournament()
        val owner =
            tournamentUserRepository.findByIds(listOf(tournament.ownerTournamentUserId)).firstOrNull()
                // 토너먼트가 있으면 오너 TournamentUser 도 반드시 있다(create 가 함께 만든다) — 없으면 데이터 파손이다.
                ?: error("토너먼트 오너 행이 없다 (tournamentId=$tournamentId, ownerTournamentUserId=${tournament.ownerTournamentUserId})")
        return owner.userId
    }

    fun addItemFromLink(command: AddTournamentItemFromLinkCommand): Long {
        // persist 안에서 정원까지 포함해 최종 판정을 다시 하므로 여기 검증은 사전 확인이다.
        tournamentItemPersistenceService.verifyCanAddItems(CheckTournamentItemsAddableQuery(userId = command.userId, tournamentId = command.tournamentId))
        val link = ProductLink.parse(command.url)
        val register = RegisterTournamentLinkCommand(userId = command.userId, tournamentId = command.tournamentId, link = link)
        tournamentItemPersistenceService.rejectIfAlreadyAdded(register)
        itemRegistrar.accept(link, ownerIdOf(command.tournamentId))
        return tournamentItemPersistenceService.persistLinkItem(register)
    }

    // 발급 단계에선 tournament_item 을 만들지 않아 정원 최종 판정은 confirm 으로 미룬다.
    fun presignImageUploads(command: PresignTournamentImageUploadsCommand): List<PresignedRawUploadResult> {
        if (command.uploadFormats.size !in MIN_IMAGE_COUNT..MAX_IMAGE_COUNT) throw TournamentException.invalidImageCount()
        tournamentItemPersistenceService.verifyCanAddItems(CheckTournamentItemsAddableQuery(userId = command.userId, tournamentId = command.tournamentId))
        itemQuotaGuard.consume(ownerIdOf(command.tournamentId), command.uploadFormats.size, ItemErrorCode.QUOTA_EXCEEDED)
        return imagePresignService.presignProductUploads(command.uploadFormats)
    }

    fun confirmImageRegistration(command: ConfirmTournamentImageRegistrationCommand): List<Long> {
        if (command.imageKeys.size !in MIN_IMAGE_COUNT..MAX_IMAGE_COUNT) throw TournamentException.invalidImageCount()
        tournamentItemPersistenceService.verifyCanAddItems(CheckTournamentItemsAddableQuery(userId = command.userId, tournamentId = command.tournamentId))
        imagePresignService.verifyUploaded(command.imageKeys)
        return tournamentItemPersistenceService.registerImages(command)
    }

    // S3 업로드가 트랜잭션 안에 들어가지 않게 영속화만 applyUserInput 에 맡긴다
    fun updateItem(command: UpdateTournamentItemCommand) {
        command.image?.let { tournamentItemPersistenceService.validateUserInput(command) }
        val imageUrl =
            command.image?.let {
                imageStorage.upload(it.bytes, "tournament-items/${UUID.randomUUID()}.${it.extension}", it.mimeType)
            }
        UniqueConflictRetry.once("tournamentItem=${command.tournamentItemId}") {
            tournamentItemPersistenceService.applyUserInput(command.toApplyUserInput(imageUrl))
        }
    }

    companion object {
        private const val MIN_IMAGE_COUNT = 1
        private const val MAX_IMAGE_COUNT = 5
    }
}
