package com.depromeet.piki.auth.service

import java.util.UUID

/**
 * 로그아웃한 기기에 남은 것의 정리. 기기별 상태를 가진 모듈이 구현한다.
 *
 * 세션을 끊은 뒤에 불리고, 실패해도 로그아웃은 성공한다. 기기를 알 수 없는 로그아웃에서는 불리지 않는다.
 */
interface LogoutCleanupPort {
    fun cleanUp(
        userId: UUID,
        deviceId: String,
    )
}
