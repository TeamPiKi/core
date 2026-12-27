package com.depromeet.piki.announcement.domain

import java.time.LocalDateTime
import java.util.Base64

// 복합 커서 — 정렬 키(sentAt, id)를 그대로 담는다. 클라이언트엔 base64 한 줄(opaque)로 인코딩해 내려가고, 다시 받아 디코딩한다.
// 단일 id 가 아니라 (sentAt, id) 두 좌표가 필요한 이유는 sentAt 동시각 tie-breaker(id) 때문.
data class AnnouncementCursor(
    val sentAt: LocalDateTime,
    val id: Long,
) {
    // "{ISO-8601 LocalDateTime}_{id}" 를 base64 URL-safe 로 — 내부 정렬 키를 노출하지 않고 한 토큰으로 주고받는다.
    fun encode(): String = Base64.getUrlEncoder().withoutPadding().encodeToString("$sentAt$DELIM$id".toByteArray())

    companion object {
        private const val DELIM = "_"

        // 잘못된 커서(임의 문자열·변조)는 null → 컨트롤러가 400 으로 변환한다. ISO LocalDateTime 엔 '_' 가 없어 마지막 '_' 로 가른다.
        fun decode(raw: String): AnnouncementCursor? =
            runCatching {
                val decoded = String(Base64.getUrlDecoder().decode(raw))
                val sep = decoded.lastIndexOf(DELIM)
                if (sep < 0) return null
                AnnouncementCursor(
                    sentAt = LocalDateTime.parse(decoded.substring(0, sep)),
                    id = decoded.substring(sep + 1).toLong(),
                )
            }.getOrNull()
    }
}
