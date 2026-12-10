package com.depromeet.piki.giveaway.domain

import com.depromeet.piki.common.domain.LongBaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import java.util.UUID

// 파기는 행을 지운다(하드). 상속받은 deletedAt 은 늘 null 이다
@Entity
@Table(name = "giveaway_entries")
class GiveawayEntry private constructor(
    @Column(nullable = false, updatable = false, columnDefinition = "BINARY(16)")
    val userId: UUID,

    @Column(nullable = false, updatable = false, length = InstagramHandle.MAX_LENGTH)
    val instagramId: String,

    @Column(nullable = false, updatable = false, length = EntrantEmail.MAX_LENGTH)
    val email: String,

    @Column(nullable = false, updatable = false)
    val captureImageKey: String,

    @Column(nullable = false, updatable = false)
    val marketingAgreed: Boolean,
) : LongBaseEntity() {
    companion object {
        fun of(
            userId: UUID,
            instagramId: InstagramHandle,
            email: EntrantEmail,
            captureImageKey: GiveawayCaptureKey,
            marketingAgreed: Boolean,
        ): GiveawayEntry = GiveawayEntry(userId, instagramId.value, email.value, captureImageKey.value, marketingAgreed)
    }
}
