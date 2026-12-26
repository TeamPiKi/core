package com.depromeet.piki.user.service

import com.depromeet.piki.common.storage.ImageStorage
import com.depromeet.piki.image.domain.ProfileImageKey
import com.depromeet.piki.user.domain.IdentityType
import com.depromeet.piki.user.domain.UserException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.util.UUID

// 회원 탈퇴 오케스트레이터. DB cascade(WithdrawalPersistenceService.@Transactional)를 먼저 끝내고,
// 그 다음 외부 의존성(WithdrawalCleanupPort · S3 프로필)을 트랜잭션 밖에서 처리한다.
// 외부 호출을 트랜잭션 안에 넣지 않는 이유는 트랜잭션 경계 규약과 동일 — DB 커넥션을 외부 latency 동안 잡지 않기 위함.
@Service
class WithdrawalService(
    private val userService: UserService,
    private val withdrawalPersistenceService: WithdrawalPersistenceService,
    private val withdrawalCleanupPorts: List<WithdrawalCleanupPort>,
    private val imageStorage: ImageStorage,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun withdraw(userId: UUID) {
        // 탈퇴는 MEMBER 전용. 게스트는 PII 도 없고 공유 토너먼트 참조 때문에 하드삭제도 불가하며, 스토어 요건은 계정 기준 → 403.
        // 멀쩡한 게스트 클라이언트가 정상 요청으로 닿을 수 있는 계약이라 커스텀 예외로 막는다(도메인 check 가 아닌 경계 검증).
        // 활성 조회(findActiveById)를 쓰지 않는다 — 재탈퇴는 이미 목표 상태이므로 409 가 아니라 멱등 성공이어야 한다.
        val user = userService.findById(userId)
        if (user.identityType == IdentityType.GUEST) throw UserException.guestCannotWithdraw()

        // 1. DB cascade (짧은 트랜잭션). 이미 tombstone 이면 멱등하게 통과.
        withdrawalPersistenceService.withdraw(userId)

        // 2. 다른 모듈의 외부 정리(토큰 무효화·SSE 종료 등) — best-effort, 트랜잭션 밖.
        withdrawalCleanupPorts.forEach { cleanup ->
            runCatching { cleanup.cleanUp(userId) }
                .onFailure { e ->
                    log.warn("탈퇴 정리 실패(후속 정리 대상) cleanup={} userId={}", cleanup.javaClass.simpleName, userId, e)
                }
        }

        // 3. S3 프로필 이미지 파기 — best-effort, 트랜잭션 밖. tombstone 이 users.profile_image 를 기본 아바타로
        //    덮어 DB 포인터는 이미 정리됐고, 여기선 S3 객체 자체(얼굴 등 PII)를 prefix 통째로 삭제한다(PIPA·Apple 5.1.1(v)).
        //    객체가 없으면 no-op 이라 항상 호출해도 안전. 실패해도 탈퇴 자체는 성공 처리하고 후속 정리 대상으로 로그만 남긴다.
        runCatching { imageStorage.deleteByPrefix(ProfileImageKey.prefixOf(userId)) }
            .onFailure { e -> log.warn("탈퇴 S3 프로필 정리 실패(후속 정리 대상) userId={}", userId, e) }

        log.info("회원 탈퇴 완료 userId={}", userId)
    }
}
