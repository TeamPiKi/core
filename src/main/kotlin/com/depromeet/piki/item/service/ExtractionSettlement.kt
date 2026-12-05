package com.depromeet.piki.item.service

import com.depromeet.piki.item.domain.ItemStatus

// 추출 결과를 파싱 요청에 반영한 결과. 반영하지 않은 두 경우도 정상 흐름이라 예외로 두지 않음
sealed interface ExtractionSettlement {
    data class Applied(
        val status: ItemStatus,
    ) : ExtractionSettlement

    // 같은 결과가 다시 배달됐거나 기한 안전망이 먼저 닫음
    data object Superseded : ExtractionSettlement

    // 탈퇴로 슬롯 행이 사라져 결과를 받을 곳이 없음
    data object Discarded : ExtractionSettlement
}
