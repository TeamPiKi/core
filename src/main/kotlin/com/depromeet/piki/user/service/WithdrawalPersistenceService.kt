package com.depromeet.piki.user.service

import com.depromeet.piki.user.domain.UserException
import com.depromeet.piki.user.event.UserWithdrawn
import com.depromeet.piki.user.repository.UserDetailRepository
import com.depromeet.piki.user.repository.UserRepository
import org.slf4j.LoggerFactory
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

// 탈퇴의 DB 변경(cascade)만 짧은 단일 트랜잭션으로 묶는 빈. Redis/SSE 같은 외부 의존성은 여기서 다루지 않고
// 오케스트레이터(WithdrawalService)가 트랜잭션 밖에서 처리한다. 별도 빈으로 분리해 Spring AOP proxy 를 거치게 함으로써
// self-invocation 으로 @Transactional 이 무력화되는 함정을 피한다.
@Service
class WithdrawalPersistenceService(
    private val userRepository: UserRepository,
    private val userDetailRepository: UserDetailRepository,
    private val withdrawnDataErasePorts: List<WithdrawnDataErasePort>,
    private val defaultProfileImages: DefaultProfileImages,
    private val eventPublisher: ApplicationEventPublisher,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    // 회원 탈퇴 DB cascade. MEMBER 전용 — 게스트는 호출부가 사전에 거른다.
    // 멱등: 이미 tombstone(deletedAt 이 채워진 상태) 이면 아무 것도 하지 않고 즉시 반환(double-request 안전).
    @Transactional
    fun withdraw(userId: UUID) {
        // user 행을 FOR UPDATE 로 먼저 잠근다(#776). 활성 유저 쓰기 경로(프로필 수정·wish 등록·FCM 등록)는
        // 전부 user 행을 첫 락으로 잡으므로, 탈퇴 cascade 도 자식 테이블(wishes·user_devices 등)을 건드리기 전에
        // user 행을 먼저 잠가 락 순서를 "user → 자식" 하나로 통일한다. 이 통일이 없으면 cascade 는 자식부터 지우고
        // user UPDATE 는 커밋까지 미뤄져(save), 쓰기 경로(user→자식)와 락 순서가 엇갈려 데드락이 난다.
        val user = userRepository.findByIdForUpdate(userId) ?: throw UserException.notFound()
        user.deletedAt?.let {
            log.info("이미 탈퇴 처리된 유저 — cascade 생략(멱등) userId={}", userId)
            return
        }

        // 1. users 익명 tombstone 전이(softDelete + 닉네임/프로필 비식별화). 게스트면 도메인 check 위반 → 500.
        //    (정상 흐름은 호출부가 게스트를 403 으로 막아 여기 닿지 않는다.)
        //    프사는 탈퇴 전용 기본 아바타로 덮는다 — 공유 토너먼트 히스토리엔 참여자로 남으므로 빈 값이 아니라
        //    "탈퇴한 유저" 를 나타내는 이미지가 필요하다. URL 은 env 별 버킷을 흡수하도록 DefaultProfileImages 가 조립한다.
        user.withdraw(defaultProfileImages.deleted())
        userRepository.save(user)

        // 2. user_details 하드삭제 — socialId 즉시 파기(PIPA "지체없이 파기"), UNIQUE 풀려 재가입 가능.
        userDetailRepository.deleteByUserId(userId)

        // 3. 다른 모듈의 개인 데이터 파기. 공유 토너먼트처럼 남아야 하는 참조는 tombstone users 행이 받는다.
        val erased = withdrawnDataErasePorts.associate { it.javaClass.simpleName to it.erase(userId) }

        eventPublisher.publishEvent(UserWithdrawn(userId))

        log.info("회원 탈퇴 cascade 완료 userId={} erased={}", userId, erased)
    }
}
