package com.depromeet.piki.user.service

import java.util.UUID

/**
 * 탈퇴가 커밋된 뒤의 외부 정리(Redis·S3·연결). 실패해도 탈퇴와 나머지 정리는 그대로 진행된다.
 */
interface WithdrawalCleanupPort {
    fun cleanUp(userId: UUID)
}
