package com.depromeet.piki.giveaway.service

import com.depromeet.piki.common.storage.ImageStorage
import com.depromeet.piki.common.storage.S3Properties
import com.depromeet.piki.giveaway.config.GiveawayProperties
import com.depromeet.piki.giveaway.domain.GiveawayCaptureKey
import com.depromeet.piki.giveaway.domain.GiveawayCaptureSize
import com.depromeet.piki.giveaway.domain.GiveawayEntry
import com.depromeet.piki.giveaway.domain.GiveawayEntryForm
import com.depromeet.piki.giveaway.domain.GiveawayException
import com.depromeet.piki.giveaway.repository.GiveawayEntryRepository
import com.depromeet.piki.giveaway.service.dto.EnterGiveawayCommand
import com.depromeet.piki.giveaway.service.dto.GiveawayCaptureUploadResult
import com.depromeet.piki.giveaway.service.dto.MyGiveawayEntryResult
import com.depromeet.piki.giveaway.service.dto.PresignGiveawayCaptureCommand
import com.depromeet.piki.image.domain.ImageUploadException
import com.depromeet.piki.image.domain.ProductImage
import com.depromeet.piki.user.domain.IdentityType
import com.depromeet.piki.user.service.UserService
import org.slf4j.LoggerFactory
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.UUID

// 트랜잭션을 걸지 않는다. S3 확인이 끼고, 동시 응모의 unique 위반을 409 로 바꾸려면 저장이 자기 트랜잭션에서 끝나야 한다
@Service
class GiveawayEntryService(
    private val giveawayEntryRepository: GiveawayEntryRepository,
    private val giveawayEntryWriter: GiveawayEntryWriter,
    private val giveawayProperties: GiveawayProperties,
    private val userService: UserService,
    private val imageStorage: ImageStorage,
    private val s3Properties: S3Properties,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun presignCapture(command: PresignGiveawayCaptureCommand): GiveawayCaptureUploadResult {
        requireEligible(command.userId)
        val size = GiveawayCaptureSize.of(command.contentLength)
        val key = GiveawayCaptureKey.newFor(command.userId, ProductImage.extensionForMimeType(command.contentType))
        val url = imageStorage.presignUpload(key.value, command.contentType, size.bytes, s3Properties.presignedUploadExpiry)
        return GiveawayCaptureUploadResult(imageKey = key, uploadUrl = url, contentType = command.contentType)
    }

    fun enter(command: EnterGiveawayCommand): GiveawayEntry {
        requireEligible(command.userId)
        val form = GiveawayEntryForm.of(command.instagramId, command.email, command.privacyAgreed, command.marketingAgreed)
        val captureKey = GiveawayCaptureKey.parse(command.captureImageKey, owner = command.userId)
        if (!imageStorage.exists(captureKey.value)) throw ImageUploadException.notUploaded()
        val entry =
            try {
                giveawayEntryWriter.save(form.toEntry(command.userId, captureKey))
            } catch (e: DataIntegrityViolationException) {
                throw GiveawayException.alreadyEntered()
            }
        log.info("이벤트 응모 userId={} marketingAgreed={}", command.userId, entry.marketingAgreed)
        return entry
    }

    fun getMyEntry(userId: UUID): MyGiveawayEntryResult {
        val period = giveawayProperties.period()
        return MyGiveawayEntryResult(
            entered = giveawayEntryRepository.existsByUserId(userId),
            closed = period.isClosedAt(Instant.now()),
            closesAt = period.closesAt,
        )
    }

    // 발급에서도 본다. 막지 않으면 마감 뒤나 응모를 마친 뒤에도 공개 버킷에 캡처가 계속 올라온다
    private fun requireEligible(userId: UUID) {
        val user = userService.findActiveById(userId)
        if (user.identityType != IdentityType.MEMBER) throw GiveawayException.guestCannotEnter()
        giveawayProperties.period().requireOpenAt(Instant.now())
        if (giveawayEntryRepository.existsByUserId(userId)) throw GiveawayException.alreadyEntered()
    }
}
