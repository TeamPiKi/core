package com.depromeet.piki.item.service

import io.github.m_a_king.redis.streams.AcknowledgeMode
import io.github.m_a_king.redis.streams.RedisStreamListener
import org.slf4j.LoggerFactory
import org.springframework.data.redis.connection.stream.MapRecord
import org.springframework.stereotype.Component

@Component
class ParseResultConsumer(
    private val parseResultApplier: ParseResultApplier,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @RedisStreamListener(
        stream = ParseResultMessage.STREAM,
        group = ParseResultMessage.GROUP,
        acknowledgeMode = AcknowledgeMode.ACKNOWLEDGE_AND_DELETE,
    )
    fun onMessage(message: MapRecord<String, String, String>) {
        val result = ParseResultMessage.of(message.value) ?: return logMalformed(message)
        parseResultApplier.apply(result)
    }

    private fun logMalformed(message: MapRecord<String, String, String>) {
        log.error("item.parse.result.malformed message={} fields={}", message.id, message.value.keys)
    }
}
