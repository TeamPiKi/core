package com.depromeet.piki.auth.service

import com.depromeet.piki.auth.service.dto.TakeOverGuestPlayCommand
import com.depromeet.piki.user.domain.IdentityType
import com.depromeet.piki.user.repository.UserRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

// 게스트로 하던 플레이를 방금 로그인한 회원 계정으로 옮긴다(#1081).
//
// 왜 필요한가: 소셜 로그인은 세 갈래인데, "그 소셜에 이미 회원 계정이 있음" 갈래는 게스트 userId 를 버리고
// 기존 회원으로 로그인한다(SocialAccountService.resolveUser 1번). 게스트 승격 갈래와 달리 userId 가 바뀌므로
// 게스트로 만든 참여 행이 버려진 계정에 남아, 결과 화면이 "참여자가 아님"(403)이 된다.
// 마스킹(#1060)이 그 화면에서 로그인을 유도하므로, 유도에 응한 사람이 정확히 이 지점에서 막힌다.
//
// 별도 빈인 이유는 SocialAccountWriter 와 같다 — 호출자(resolveUser)가 비트랜잭션이라 self-invocation 이면
// proxy 를 안 거쳐 @Transactional 이 무력화된다.
@Service
class GuestPlayTakeover(
    private val userRepository: UserRepository,
    private val guestPlayTakeoverPort: GuestPlayTakeoverPort,
) {
    // 토너먼트 플레이만 옮긴다. 나머지를 옮기지 않는 이유는 아래와 같다.
    // - FCM(user_devices)은 옮기지 않는다. UserDeviceWriter 가 같은 fcm_token 을 들고 있던 이전 행을 지우고
    //   새 주인에게 넘기므로, 로그인 후 앱이 재등록하면 저절로 정리된다.
    // - 지표(user_daily_activity)는 옮기면 안 된다. PK(user_id, active_date) 충돌도 나지만, 더 큰 문제는
    //   "게스트로 활동하다 회원이 됐다" 는 사실 자체가 전환 지표의 데이터라 이미 집계된 과거 수치가 사후에 바뀐다.
    // - 알림(notifications)은 이번 범위 밖이다. 과거분이라 가치가 작아 손볼 면적만 늘린다.
    @Transactional
    fun takeOver(command: TakeOverGuestPlayCommand) {
        if (command.guestId == command.memberId) return
        // 게스트 세션이 맞는지 확인한다. 회원 토큰을 들고 다른 회원으로 로그인하는 경우까지 데이터를 옮기면
        // 멀쩡한 계정의 플레이가 빨려 나간다 — 승계는 "버려지는 게스트" 에 한정한다.
        val guest = userRepository.findById(command.guestId) ?: return
        if (guest.identityType != IdentityType.GUEST) return
        guest.deletedAt?.let { return }

        guestPlayTakeoverPort.takeOver(command.guestId, command.memberId)
    }
}
