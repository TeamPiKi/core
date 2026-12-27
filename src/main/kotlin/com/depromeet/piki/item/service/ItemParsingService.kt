package com.depromeet.piki.item.service

import com.depromeet.piki.item.domain.Item
import com.depromeet.piki.item.domain.ItemParseRequest
import com.depromeet.piki.item.domain.ItemSnapshot
import com.depromeet.piki.item.domain.ItemStatus
import com.depromeet.piki.item.event.ItemParsingCompleted
import com.depromeet.piki.item.event.ItemParsingFailed
import com.depromeet.piki.item.event.ItemParsingIncomplete
import com.depromeet.piki.item.repository.ItemParseRequestRepository
import com.depromeet.piki.item.repository.ItemRepository
import com.depromeet.piki.item.repository.ItemSnapshotRepository
import com.depromeet.piki.item.service.dto.ApplyExtractedCommand
import com.depromeet.piki.product.domain.ProductLink
import com.depromeet.piki.product.service.ProductSnapshot
import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class ItemParsingService(
    private val itemRepository: ItemRepository,
    private val itemSnapshotRepository: ItemSnapshotRepository,
    private val itemParseRequestRepository: ItemParseRequestRepository,
    private val itemResolver: ItemResolver,
    private val itemSlots: ItemSlots,
    private val eventPublisher: ApplicationEventPublisher,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun applyExtracted(command: ApplyExtractedCommand): ExtractionSettlement {
        val request = itemParseRequestRepository.findInProgressForUpdate(command.requestId) ?: return ExtractionSettlement.Superseded
        return settleExtracted(request, command.extracted)
    }

    @Transactional
    fun applyFailed(requestId: Long): Boolean {
        val request = itemParseRequestRepository.findInProgressForUpdate(requestId) ?: return false
        settleFailed(request, observeRefresh = true)
        return true
    }

    // 결과 없이 기한으로 닫는 경우는 원인이 전달 중단이라 정체 URL 실패 관측(logRefreshFailure)에 남기지 않음
    @Transactional
    fun expire(requestId: Long): Boolean {
        val request = itemParseRequestRepository.findInProgressForUpdate(requestId) ?: return false
        settleFailed(request, observeRefresh = false)
        return true
    }

    private fun settleExtracted(
        request: ItemParseRequest,
        extracted: ProductSnapshot,
    ): ExtractionSettlement {
        val slot =
            when (val state = itemSlots.find(request.slot)) {
                is ItemSlotState.Present -> state
                ItemSlotState.Gone -> return discard(request)
            }
        if (!ItemSnapshot.accepts(extracted)) {
            closeFailed(request, slot, observeRefresh = true)
            return ExtractionSettlement.Applied(ItemStatus.FAILED)
        }
        val item = itemOf(request, slot, extracted.finalUrl)
        val version = itemSnapshotRepository.save(ItemSnapshot.extracted(item.getId(), extracted, slot.owner))
        val fill = itemSlots.fill(request.slot, item.getId())
        request.succeed()
        when (fill) {
            ItemSlotFill.Filled -> eventPublisher.publishEvent(parsingFact(request, slot, version))
            // 합침 사실은 ItemSlots 가 발행한다
            is ItemSlotFill.AlreadyHeld -> Unit
        }
        return ExtractionSettlement.Applied(if (version.isReady()) ItemStatus.READY else ItemStatus.INCOMPLETE)
    }

    private fun settleFailed(
        request: ItemParseRequest,
        observeRefresh: Boolean,
    ) {
        when (val state = itemSlots.find(request.slot)) {
            is ItemSlotState.Present -> closeFailed(request, state, observeRefresh)
            ItemSlotState.Gone -> discard(request)
        }
    }

    // 탈퇴로 슬롯 행이 하드 삭제되면 결과를 받을 곳이 없어 알림 없이 닫는다
    private fun discard(request: ItemParseRequest): ExtractionSettlement.Discarded {
        request.fail()
        return ExtractionSettlement.Discarded
    }

    // 아이템 행을 잠가 토너먼트 시작과 버전 생성을 직렬화한다
    private fun itemOf(
        request: ItemParseRequest,
        slot: ItemSlotState.Present,
        finalUrl: ProductLink?,
    ): Item {
        val resolvedId = slot.itemId ?: itemResolver.resolve(request.input, finalUrl).getId()
        val item = itemRepository.findByIdForUpdate(resolvedId) ?: error("item $resolvedId 이 없다")
        slot.itemId?.let { itemResolver.warnIfDrifted(item, finalUrl) }
        return item
    }

    private fun closeFailed(
        request: ItemParseRequest,
        slot: ItemSlotState.Present,
        observeRefresh: Boolean,
    ) {
        request.fail()
        publishFailed(request, slot)
        if (observeRefresh && request.isRefresh()) logRefreshFailure(request, slot)
    }

    private fun publishFailed(
        request: ItemParseRequest,
        slot: ItemSlotState.Present,
    ) {
        eventPublisher.publishEvent(
            ItemParsingFailed(
                slot = request.slot,
                owner = slot.owner,
                refresh = request.isRefresh(),
            ),
        )
    }

    // 정체 URL 은 리다이렉트의 끝이라 앞선 홉이 만든 쿠키·상태 없이는 안 열리는 페이지일 수 있다. 대응 코드를 두기 전에 실제로 생기는지 본다
    private fun logRefreshFailure(
        request: ItemParseRequest,
        slot: ItemSlotState.Present,
    ) {
        log.error(
            "item.refresh.failed request={} item={} url=\"{}\" 정체 URL 로 다시 가져오지 못함",
            request.getId(),
            slot.itemId,
            request.inputValue,
        )
    }

    private fun parsingFact(
        request: ItemParseRequest,
        slot: ItemSlotState.Present,
        version: ItemSnapshot,
    ): Any {
        val refresh = request.isRefresh()
        return if (version.isReady()) {
            ItemParsingCompleted(request.slot, slot.owner, version.itemId, version.getId(), refresh)
        } else {
            ItemParsingIncomplete(request.slot, slot.owner, version.itemId, version.getId(), refresh)
        }
    }
}
