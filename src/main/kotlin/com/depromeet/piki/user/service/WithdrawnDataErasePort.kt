package com.depromeet.piki.user.service

import java.util.UUID

/**
 * 탈퇴한 회원의 개인 데이터 파기. 회원의 개인 데이터를 저장하는 모듈이 구현한다.
 *
 * 회원 행을 잠근 탈퇴 트랜잭션 안에서 불린다. 하나라도 실패하면 탈퇴 전체가 되돌아가고, 외부 호출은 [WithdrawalCleanupPort] 에 둔다.
 * 구현끼리의 순서는 정해져 있지 않다.
 */
interface WithdrawnDataErasePort {
    /** 지운 행 수를 돌려준다. */
    fun erase(userId: UUID): Int
}
