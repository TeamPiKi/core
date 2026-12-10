package com.depromeet.piki.giveaway.repository

import com.depromeet.piki.giveaway.domain.GiveawayEntry
import org.springframework.stereotype.Repository
import java.util.UUID

@Repository
class GiveawayEntryRepositoryImpl(
    private val giveawayEntryJpaRepository: GiveawayEntryJpaRepository,
) : GiveawayEntryRepository {
    override fun save(entry: GiveawayEntry): GiveawayEntry = giveawayEntryJpaRepository.save(entry)

    override fun existsByUserId(userId: UUID): Boolean = giveawayEntryJpaRepository.existsByUserId(userId)

    override fun hardDeleteByUserId(userId: UUID): Int = giveawayEntryJpaRepository.hardDeleteByUserId(userId)
}
