package com.depromeet.piki.item.service

import com.depromeet.piki.product.rule.ExtractionRuleSourceRepository
import io.github.m_a_king.redis.streams.AcknowledgeMode
import io.github.m_a_king.redis.streams.RedisStreamListener
import org.slf4j.LoggerFactory
import org.springframework.data.redis.connection.stream.MapRecord
import org.springframework.stereotype.Component
import java.time.LocalDateTime

@Component
class ParseResultConsumer(
    private val parseResultApplier: ParseResultApplier,
    private val ruleSourceRepository: ExtractionRuleSourceRepository,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @RedisStreamListener(
        stream = ParseResultMessage.STREAM,
        group = ParseResultMessage.GROUP,
        acknowledgeMode = AcknowledgeMode.ACKNOWLEDGE_AND_DELETE,
        exhaustedHandler = ParseResultExhaustedHandler.BEAN_NAME,
    )
    fun onMessage(message: MapRecord<String, String, String>) {
        val result = ParseResultMessage.of(message.value) ?: return logMalformed(message)
        parseResultApplier.apply(result)
        // 적용 뒤에 따로 쓴다. applier 는 결과를 버리는 갈래(이미 끝난 요청 등)에서 일찍 돌아가지만 자리는 그때도 읽혔다
        markRuleSourcesRead(result)
    }

    // 기록은 화면 표시용이라 실패해도 결과 처리를 다시 시키지 않는다
    private fun markRuleSourcesRead(result: ParseResultMessage) {
        try {
            ruleSourceRepository.markRead(result.ruleSourceIds(), LocalDateTime.now())
        } catch (e: RuntimeException) {
            log.warn("extraction rule source read mark failed requestId={} cause={}", result.requestId, e.toString())
        }
    }

    private fun logMalformed(message: MapRecord<String, String, String>) {
        // 에러 알림 규칙이 item.parse.result 가 들어간 줄을 제외해 그 이름을 피함
        log.error("item.parse.malformed message={} fields={}", message.id, message.value.keys)
    }
}
