package com.depromeet.piki.item.domain

enum class ParseRequestStatus(
    val description: String,
) {
    PENDING("결과를 기다리는 중"),
    SUCCEEDED("추출 결과를 반영함"),
    FAILED("실패로 닫음"),
}
