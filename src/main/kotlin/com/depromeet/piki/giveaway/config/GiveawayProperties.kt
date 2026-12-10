package com.depromeet.piki.giveaway.config

import com.depromeet.piki.giveaway.domain.GiveawayPeriod
import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.OffsetDateTime

// 오프셋을 붙인 순간으로 받는다. 오프셋 없는 LocalDateTime 은 전역 직렬화기가 UTC 로 보고 응답에 9시간을 더한다(JacksonConfig)
@ConfigurationProperties(prefix = "giveaway")
data class GiveawayProperties(
    val closesAt: OffsetDateTime = OffsetDateTime.parse("2026-12-25T00:00:00+09:00"),
) {
    fun period(): GiveawayPeriod = GiveawayPeriod(closesAt.toInstant())
}
