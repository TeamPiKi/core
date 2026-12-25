package com.depromeet.piki.admin.extraction

import com.depromeet.piki.common.config.ConditionalOnAdminEnabled
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneOffset

// 호출 한 번이 몰 페이지를 여러 번 받고 렌더까지 시켜, 토큰이 새면 이 경로가 남의 사이트로 요청을 쏘는 통로가 된다
@Component
@ConditionalOnAdminEnabled
class OpsBotQuota(
    private val redis: StringRedisTemplate,
) {
    fun tryConsume(): Boolean {
        val key = KEY_PREFIX + LocalDate.now(ZoneOffset.UTC)
        val count = redis.opsForValue().increment(key) ?: return false
        if (count == 1L) redis.expire(key, KEY_TTL)
        return count <= DAILY_LIMIT
    }

    companion object {
        internal const val KEY_PREFIX = "ops-bot:calls:"
        internal const val DAILY_LIMIT = 20L
        private val KEY_TTL: Duration = Duration.ofDays(2)
    }
}
