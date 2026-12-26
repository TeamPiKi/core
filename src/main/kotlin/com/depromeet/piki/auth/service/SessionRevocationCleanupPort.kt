package com.depromeet.piki.auth.service

import java.util.UUID

/**
 * 계정은 남기고 모든 세션을 끊은 뒤의 정리. 살아 있는 연결을 가진 모듈이 구현한다.
 *
 * 토큰 재발급을 막은 뒤에 불린다. [LogoutCleanupPort] 와 달리 실패가 그대로 전파되어 남은 정리를 건너뛴다.
 */
interface SessionRevocationCleanupPort {
    fun cleanUp(userId: UUID)
}
