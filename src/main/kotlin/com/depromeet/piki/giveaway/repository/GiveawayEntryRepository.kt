package com.depromeet.piki.giveaway.repository

import com.depromeet.piki.giveaway.domain.GiveawayEntry
import java.util.UUID

interface GiveawayEntryRepository {
    fun save(entry: GiveawayEntry): GiveawayEntry

    fun existsByUserId(userId: UUID): Boolean

    fun hardDeleteByUserId(userId: UUID): Int
}
