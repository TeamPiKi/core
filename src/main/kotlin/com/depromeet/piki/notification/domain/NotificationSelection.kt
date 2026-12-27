package com.depromeet.piki.notification.domain

// 읽음·삭제가 겨누는 알림. 요청 DTO 의 all XOR ids 검증을 통과한 "정확히 한 가지" 의도를 타입으로 고정한다
sealed interface NotificationSelection {
    data object All : NotificationSelection

    // 본인 소유만 반영되고 타인·없는 id 는 무영향이다
    data class Ids(
        val ids: List<Long>,
    ) : NotificationSelection
}
