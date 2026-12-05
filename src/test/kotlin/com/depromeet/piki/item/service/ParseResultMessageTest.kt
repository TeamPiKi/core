package com.depromeet.piki.item.service

import com.depromeet.piki.common.exception.ErrorCategory
import com.depromeet.piki.contracts.extraction.v1.ExtractionErrorCode
import com.depromeet.piki.product.service.remote.ProductExtractorException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals

class ParseResultMessageTest {
    // 모르는 code 는 확정 실패로 읽혀, 이 code 가 계약에 없는 빌드면 붐벼서 실패한 사진이 재시도 없이 끝난다
    @Test
    fun `사진 변환 대기 초과 code 는 다시 시도할 일시 실패로 읽는다`() {
        val failure = ParseResultMessage(1L, ExtractionErrorCode.IMAGE_BUSY.name, emptyMap()).toFailure()

        assertIs<ProductExtractorException>(failure)
        assertEquals(ErrorCategory.RETRYABLE, failure.category)
    }

    @Test
    fun `모르는 code 는 확정 실패로 읽는다`() {
        val failure = ParseResultMessage(1L, "NO_SUCH_CODE", emptyMap()).toFailure()

        assertIs<ProductExtractorException>(failure)
        assertNotEquals(ErrorCategory.RETRYABLE, failure.category)
    }
}
