package com.depromeet.piki.item.service

import com.depromeet.piki.item.domain.ItemStatus
import com.depromeet.piki.item.repository.ItemParseRequestRepository
import com.depromeet.piki.product.domain.ParseInputType
import com.depromeet.piki.product.service.ProductSnapshot
import io.micrometer.core.instrument.MeterRegistry
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.LocalDateTime

// 실패율 알림·대시보드(terraform-grafana)는 이 줄을, 메트릭은 카운터를 세므로 둘이 어긋나지 않게 결과는 여기서만 남김
@Component
class ItemParseResultRecorder(
    private val meterRegistry: MeterRegistry,
    private val itemParseRequestRepository: ItemParseRequestRepository,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun recordSettled(
        result: ParseResultMessage,
        status: ItemStatus,
        extracted: ProductSnapshot,
    ) {
        val requestId = result.requestId
        val fields = codeOf(result) + missingOf(extracted, status)
        when (status) {
            ItemStatus.READY -> recordSucceeded(requestId, ItemParsingMetrics.RESULT_READY, fields)
            ItemStatus.INCOMPLETE -> recordSucceeded(requestId, ItemParsingMetrics.RESULT_INCOMPLETE, fields)
            ItemStatus.FAILED -> recordFailed(requestId, ParseFailureReason.EXTRACT_QUALITY, fields)
            ItemStatus.PARSING -> error("추출 전이가 만들 수 없는 상태 $status")
        }
    }

    fun recordFailed(
        result: ParseResultMessage,
        reason: ParseFailureReason,
    ) {
        recordFailed(result.requestId, reason, codeOf(result))
    }

    fun recordFailed(
        requestId: Long,
        reason: ParseFailureReason,
        fields: String,
    ) {
        record(requestId, ItemParsingMetrics.RESULT_FAILED, reason.metricLabel, fields)
    }

    private fun recordSucceeded(
        requestId: Long,
        result: String,
        fields: String,
    ) {
        record(requestId, result, ItemParsingMetrics.REASON_NONE, fields)
    }

    private fun record(
        requestId: Long,
        result: String,
        reason: String,
        fields: String,
    ) {
        log.info(
            "item.parse.result request={} result={} reason={} {}{}",
            requestId,
            result,
            reason,
            subjectOf(requestId),
            fields,
        )
        // 라벨 키 집합이 경로마다 다르면 Prometheus 가 뒤 시계열을 조용히 버림(#465). host 는 카디널리티가 무한이라 라벨 대신 로그로 봄
        meterRegistry.counter(METRIC, TAG_RESULT, result, TAG_REASON, reason).increment()
    }

    private fun codeOf(result: ParseResultMessage): String = "code=${result.code}"

    private fun missingOf(
        extracted: ProductSnapshot,
        status: ItemStatus,
    ): String {
        if (status != ItemStatus.INCOMPLETE) return ""
        return " missing=${ItemParsingMetrics.missingFieldsOf(extracted)}"
    }

    // latency 는 요청을 만든 때부터 결과를 반영한 때까지. 스트림에서 기다린 시간이 들어감
    private fun subjectOf(requestId: Long): String {
        val request = runCatchingException { itemParseRequestRepository.findById(requestId) }.getOrNull() ?: return ""
        val latency = "latency=${Duration.between(request.createdAt, LocalDateTime.now()).toMillis()}ms"
        return when (request.inputType) {
            ParseInputType.LINK -> "$latency type=link url=\"${request.inputValue}\" "
            ParseInputType.IMAGE -> "$latency type=image key=${request.inputValue} "
        }
    }

    companion object {
        private const val METRIC = "item.parsing"
        private const val TAG_RESULT = "result"
        private const val TAG_REASON = "reason"
    }
}
