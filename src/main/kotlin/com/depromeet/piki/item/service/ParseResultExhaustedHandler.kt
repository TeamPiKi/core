package com.depromeet.piki.item.service

import io.github.m_a_king.redis.streams.ExhaustedEntry
import io.github.m_a_king.redis.streams.ExhaustedEntryHandler
import org.slf4j.LoggerFactory
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.stereotype.Component

@Component(ParseResultExhaustedHandler.BEAN_NAME)
class ParseResultExhaustedHandler(
    private val redis: StringRedisTemplate,
) : ExhaustedEntryHandler {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun handle(exhausted: ExhaustedEntry) {
        val entry = exhausted.entry()
        // 에러 알림 규칙이 item.parse.result 가 들어간 줄을 제외해 그 이름을 피함
        log.error(
            "item.parse.abandoned message={} request={} deliveries={} fields={}",
            entry.id,
            ParseResultMessage.of(entry.value)?.requestId,
            exhausted.deliveries(),
            entry.value,
        )
        redis.opsForStream<String, String>().delete(ParseResultMessage.STREAM, entry.id)
    }

    companion object {
        const val BEAN_NAME = "parseResultExhaustedHandler"
    }
}
