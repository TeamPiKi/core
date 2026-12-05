package com.depromeet.piki.item.repository

import com.depromeet.piki.item.domain.ItemParseRequest
import com.depromeet.piki.item.domain.ItemSlot
import com.depromeet.piki.item.domain.ItemSlotType
import java.time.LocalDateTime
import org.springframework.data.domain.Limit
import org.springframework.stereotype.Repository

@Repository
class ItemParseRequestRepositoryImpl(
    private val itemParseRequestJpaRepository: ItemParseRequestJpaRepository,
) : ItemParseRequestRepository {
    override fun save(request: ItemParseRequest): ItemParseRequest = itemParseRequestJpaRepository.save(request)

    override fun findById(id: Long): ItemParseRequest? = itemParseRequestJpaRepository.findByIdAndDeletedAtIsNull(id)

    override fun findInProgressForUpdate(id: Long): ItemParseRequest? =
        itemParseRequestJpaRepository.findByIdForUpdate(id)?.takeIf { it.isInProgress() }

    override fun findInProgressIdsCreatedBefore(
        before: LocalDateTime,
        limit: Int,
    ): List<Long> = itemParseRequestJpaRepository.findInProgressIdsCreatedBefore(before, Limit.of(limit))

    override fun findLatestBySlots(
        type: ItemSlotType,
        ids: Collection<Long>,
    ): List<ItemParseRequest> = if (ids.isEmpty()) emptyList() else itemParseRequestJpaRepository.findLatestBySlots(type, ids)

    override fun findLatestBySlot(slot: ItemSlot): ItemParseRequest? =
        findLatestBySlots(slot.type, listOf(slot.id)).firstOrNull()
}
