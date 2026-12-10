package com.depromeet.piki.giveaway.domain

import com.depromeet.piki.image.domain.ImageUploadException

// 스토리 캡처는 원본 해상도 스크린샷이라 공용 이미지 상한(UploadSize)을 넘길 수 있어 따로 둔다
@JvmInline
value class GiveawayCaptureSize private constructor(
    val bytes: Long,
) {
    companion object {
        const val MAX_BYTES: Long = 10L * 1024 * 1024

        fun of(contentLength: Long?): GiveawayCaptureSize {
            val bytes = contentLength ?: throw ImageUploadException.invalidSize()
            if (bytes <= 0) throw ImageUploadException.invalidSize()
            if (bytes > MAX_BYTES) throw GiveawayException.captureTooLarge()
            return GiveawayCaptureSize(bytes)
        }
    }
}
