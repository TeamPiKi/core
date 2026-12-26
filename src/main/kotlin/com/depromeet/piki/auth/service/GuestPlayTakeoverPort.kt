package com.depromeet.piki.auth.service

import java.util.UUID

/**
 * 버려지는 게스트의 플레이 기록을 회원에게 옮기는 일. 플레이를 저장하는 모듈이 구현한다.
 *
 * [GuestPlayTakeover] 가 게스트임을 확인한 트랜잭션 안에서 불린다. 참여 경합의 `DataIntegrityViolationException` 은
 * 그대로 던져야 한다. 삼키면 [SocialAccountService] 가 재시도하지 못해 플레이가 영구히 유실된다.
 */
interface GuestPlayTakeoverPort {
    fun takeOver(
        guestId: UUID,
        memberId: UUID,
    )
}
