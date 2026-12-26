package com.depromeet.piki.block.service

import java.util.UUID

/**
 * 차단한 두 사람 사이에 남으면 안 되는 관계의 삭제. 그 관계를 저장하는 모듈이 구현한다.
 *
 * 두 회원 행을 잠근 차단 트랜잭션 안에서 불린다. 이미 차단한 상대를 다시 차단해도 불리므로 멱등이어야 한다.
 */
interface BlockedRelationRemovePort {
    fun removeBetween(
        userId: UUID,
        blockedId: UUID,
    )
}
