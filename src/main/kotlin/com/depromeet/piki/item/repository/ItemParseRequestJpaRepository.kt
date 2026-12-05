package com.depromeet.piki.item.repository

import com.depromeet.piki.item.domain.ItemParseRequest
import com.depromeet.piki.item.domain.ItemSlotType
import jakarta.persistence.LockModeType
import java.time.LocalDateTime
import org.springframework.data.domain.Limit
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface ItemParseRequestJpaRepository : JpaRepository<ItemParseRequest, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ItemParseRequest o where o.id = :id and o.deletedAt is null")
    fun findByIdForUpdate(
        @Param("id") id: Long,
    ): ItemParseRequest?

    fun findByIdAndDeletedAtIsNull(id: Long): ItemParseRequest?

    @Query(
        "select o from ItemParseRequest o where o.slotType = :type and o.slotId in :ids and o.deletedAt is null " +
            "and o.id = (select max(o2.id) from ItemParseRequest o2 where o2.slotType = o.slotType " +
            "and o2.slotId = o.slotId and o2.deletedAt is null)",
    )
    fun findLatestBySlots(
        @Param("type") type: ItemSlotType,
        @Param("ids") ids: Collection<Long>,
    ): List<ItemParseRequest>

    @Query(
        "select o.id from ItemParseRequest o where o.status in (com.depromeet.piki.item.domain.ParseRequestStatus.PENDING, " +
            "com.depromeet.piki.item.domain.ParseRequestStatus.PROCESSING) and o.createdAt < :before and o.deletedAt is null " +
            "order by o.createdAt asc, o.id asc",
    )
    fun findInProgressIdsCreatedBefore(
        @Param("before") before: LocalDateTime,
        limit: Limit,
    ): List<Long>
}
