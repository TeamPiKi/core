package com.depromeet.piki.giveaway.domain

@JvmInline
value class InstagramHandle private constructor(
    val value: String,
) {
    override fun toString(): String = value

    companion object {
        const val MAX_LENGTH = 30

        // 인스타그램 사용자 이름은 대소문자를 가리지 않아 소문자로 맞춘다
        private val FORMAT = Regex("^[a-z0-9._]{1,$MAX_LENGTH}$")

        fun of(raw: String?): InstagramHandle {
            val normalized = raw?.trim()?.removePrefix("@")?.lowercase() ?: throw GiveawayException.invalidInstagramId()
            if (!FORMAT.matches(normalized)) throw GiveawayException.invalidInstagramId()
            return InstagramHandle(normalized)
        }
    }
}
