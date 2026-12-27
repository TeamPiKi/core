package com.depromeet.piki.metrics.registration

interface WishExternalEntryRepository {
    fun save(entry: WishExternalEntry): WishExternalEntry
}
