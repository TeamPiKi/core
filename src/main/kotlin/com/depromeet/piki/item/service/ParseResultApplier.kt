package com.depromeet.piki.item.service

import com.depromeet.piki.item.service.dto.ApplyExtractedCommand
import com.depromeet.piki.product.domain.ProductSnapshotException
import com.depromeet.piki.product.service.ProductSnapshot
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

// 여기서 잡지 않은 예외는 스트림 소비자 밖으로 나가 에러 로그를 남기고 메시지가 다시 배달됨
@Component
class ParseResultApplier(
    private val itemParsingService: ItemParsingService,
    private val itemParseResultRecorder: ItemParseResultRecorder,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun apply(result: ParseResultMessage) {
        if (!result.isSuccess()) return closeFailed(result, ItemParsingMetrics.failureReasonOf(result.toFailure()))
        val extracted =
            try {
                result.toSnapshot()
            } catch (e: ProductSnapshotException) {
                return closeFailed(result, ItemParsingMetrics.failureReasonOf(e))
            }
        val settlement =
            try {
                applyExtracted(result.requestId, extracted)
            } catch (e: IllegalArgumentException) {
                return rejectReady(result, e)
            } catch (e: IllegalStateException) {
                return rejectReady(result, e)
            }
        when (settlement) {
            is ExtractionSettlement.Applied ->
                itemParseResultRecorder.recordSettled(result, settlement.status, extracted)
            ExtractionSettlement.Superseded -> logSuperseded(result)
            ExtractionSettlement.Discarded -> Unit
        }
    }

    private fun applyExtracted(
        requestId: Long,
        extracted: ProductSnapshot,
    ): ExtractionSettlement =
        UniqueConflictRetry.once("request=$requestId") {
            itemParsingService.applyExtracted(ApplyExtractedCommand(requestId = requestId, extracted = extracted))
        }

    // require·check·error 가 던진 예외는 같은 값으로 다시 돌려도 또 막히므로 실패로 닫음
    private fun rejectReady(
        result: ParseResultMessage,
        cause: RuntimeException,
    ) {
        log.warn(
            "item.parse.error request={} reason={} READY 전이 거부",
            result.requestId,
            ParseFailureReason.READY_REJECTED.metricLabel,
            cause,
        )
        closeFailed(result, ParseFailureReason.READY_REJECTED)
    }

    private fun closeFailed(
        result: ParseResultMessage,
        reason: ParseFailureReason,
    ) {
        if (!itemParsingService.applyFailed(result.requestId)) return logSuperseded(result)
        itemParseResultRecorder.recordFailed(result, reason)
    }

    private fun logSuperseded(result: ParseResultMessage) {
        log.info("item.parse.result.superseded request={} 이미 닫힌 요청의 결과를 버림", result.requestId)
    }
}
