package com.depromeet.piki.item.repository

import com.depromeet.piki.item.domain.ItemParseRequest
import com.depromeet.piki.item.domain.ItemSlot
import com.depromeet.piki.item.domain.ItemSlotType
import java.time.LocalDateTime

interface ItemParseRequestRepository {
    fun save(request: ItemParseRequest): ItemParseRequest

    fun findById(id: Long): ItemParseRequest?

    fun findInProgressForUpdate(id: Long): ItemParseRequest?

    fun findInProgressIdsCreatedBefore(
        before: LocalDateTime,
        limit: Int,
    ): List<Long>

    fun findLatestBySlots(
        type: ItemSlotType,
        ids: Collection<Long>,
    ): List<ItemParseRequest>

    fun findLatestBySlot(slot: ItemSlot): ItemParseRequest?
}
