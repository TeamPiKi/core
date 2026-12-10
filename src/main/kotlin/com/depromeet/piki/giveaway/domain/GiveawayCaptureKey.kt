package com.depromeet.piki.giveaway.domain

import com.depromeet.piki.image.domain.ImageUploadException
import com.depromeet.piki.image.domain.UploadedImageKey
import java.util.UUID

// 사용자 접두 아래라 탈퇴·이벤트 종료 때 접두째 지울 수 있다
@JvmInline
value class GiveawayCaptureKey private constructor(
    val value: String,
) {
    override fun toString(): String = value

    companion object {
        const val PREFIX = "giveaway-captures/"

        fun prefixOf(owner: UUID): String = "$PREFIX$owner/"

        fun newFor(
            owner: UUID,
            extension: String,
        ): GiveawayCaptureKey = GiveawayCaptureKey("${prefixOf(owner)}${UUID.randomUUID()}.$extension")

        // 주인까지 맞춘다. 남이 올린 캡처로 응모하지 못하게
        fun parse(
            raw: String?,
            owner: UUID,
        ): GiveawayCaptureKey {
            val key = raw ?: throw ImageUploadException.invalidKey()
            if (!UploadedImageKey.formatOf(prefixOf(owner)).matches(key)) throw ImageUploadException.invalidKey()
            return GiveawayCaptureKey(key)
        }
    }
}
