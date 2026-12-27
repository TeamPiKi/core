package com.depromeet.piki.metrics.registration

import org.springframework.stereotype.Repository

@Repository
class WishExternalEntryRepositoryImpl(
    private val wishExternalEntryJpaRepository: WishExternalEntryJpaRepository,
) : WishExternalEntryRepository {
    override fun save(entry: WishExternalEntry): WishExternalEntry = wishExternalEntryJpaRepository.save(entry)
}
