package com.depromeet.piki.giveaway.domain

import java.util.UUID

class GiveawayEntryForm private constructor(
    val instagramId: InstagramHandle,
    val email: EntrantEmail,
    val marketingAgreed: Boolean,
) {
    fun toEntry(
        userId: UUID,
        captureImageKey: GiveawayCaptureKey,
    ): GiveawayEntry = GiveawayEntry.of(userId, instagramId, email, captureImageKey, marketingAgreed)

    companion object {
        fun of(
            instagramId: String?,
            email: String?,
            privacyAgreed: Boolean?,
            marketingAgreed: Boolean?,
        ): GiveawayEntryForm {
            val handle = InstagramHandle.of(instagramId)
            val address = EntrantEmail.of(email)
            if (privacyAgreed != true) throw GiveawayException.privacyConsentRequired()
            return GiveawayEntryForm(handle, address, marketingAgreed ?: false)
        }
    }
}
