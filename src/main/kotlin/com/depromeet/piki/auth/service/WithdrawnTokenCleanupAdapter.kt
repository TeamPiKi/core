package com.depromeet.piki.auth.service

import com.depromeet.piki.auth.infrastructure.redis.RefreshTokenStore
import com.depromeet.piki.auth.infrastructure.redis.WithdrawnTokenStore
import com.depromeet.piki.user.service.WithdrawalCleanupPort
import io.micrometer.core.instrument.MeterRegistry
import org.slf4j.LoggerFactory
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component
import java.util.UUID

// 다른 정리보다 먼저 돈다. SSE 를 먼저 끊으면 아직 유효한 access token 으로 다시 붙을 수 있다
@Order(Ordered.HIGHEST_PRECEDENCE)
@Component
class WithdrawnTokenCleanupAdapter(
    private val refreshTokenStore: RefreshTokenStore,
    private val withdrawnTokenStore: WithdrawnTokenStore,
    private val meterRegistry: MeterRegistry,
) : WithdrawalCleanupPort {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun cleanUp(userId: UUID) {
        // 재발급은 DB 의 deletedAt 도 막아(AuthService.refresh) 재시도하지 않는다
        runCatching { refreshTokenStore.deleteAll(userId) }
            .onFailure { e ->
                log.warn("탈퇴 refresh 토큰 무효화 실패(후속 관측 대상) userId={}", userId, e)
                WithdrawalMetrics.record(meterRegistry, WithdrawalMetrics.STEP_REFRESH)
            }

        // 남은 access token 을 막는 수단은 이것뿐이라 순간 장애를 한 번 재시도한다. 더 늘리면 Redis 가 완전히 죽었을 때 탈퇴 응답만 늦어진다
        runCatching { withdrawnTokenStore.markWithdrawn(userId) }
            .recoverCatching { withdrawnTokenStore.markWithdrawn(userId) }
            .onFailure { e ->
                log.warn("탈퇴 access denylist 마킹 실패(재시도 후에도 실패, 보안 창 위험) userId={}", userId, e)
                WithdrawalMetrics.record(meterRegistry, WithdrawalMetrics.STEP_MARK_WITHDRAWN)
            }
    }
}
