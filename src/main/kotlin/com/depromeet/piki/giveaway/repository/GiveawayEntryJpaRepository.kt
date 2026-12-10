package com.depromeet.piki.giveaway.repository

import com.depromeet.piki.giveaway.domain.GiveawayEntry
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface GiveawayEntryJpaRepository : JpaRepository<GiveawayEntry, Long> {
    fun existsByUserId(userId: UUID): Boolean

    @Modifying
    @Query("DELETE FROM GiveawayEntry e WHERE e.userId = :userId")
    fun hardDeleteByUserId(
        @Param("userId") userId: UUID,
    ): Int
}
