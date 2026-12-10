package com.depromeet.piki.giveaway.domain

// 당첨 안내를 받을 주소. 계정 이메일(user_details.email)은 비어 있거나 애플 Private Relay 일 수 있어 따로 받는다
@JvmInline
value class EntrantEmail private constructor(
    val value: String,
) {
    override fun toString(): String = value

    companion object {
        const val MAX_LENGTH = 254

        private val FORMAT = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

        fun of(raw: String?): EntrantEmail {
            val trimmed = raw?.trim() ?: throw GiveawayException.invalidEmail()
            if (trimmed.length > MAX_LENGTH || !FORMAT.matches(trimmed)) throw GiveawayException.invalidEmail()
            return EntrantEmail(trimmed)
        }
    }
}
