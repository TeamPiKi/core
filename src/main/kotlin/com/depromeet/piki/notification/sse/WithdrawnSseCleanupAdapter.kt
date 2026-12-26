package com.depromeet.piki.notification.sse

import com.depromeet.piki.user.service.WithdrawalCleanupPort
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component
import java.util.UUID

// 토큰을 막은 바로 다음에 돈다. S3 정리 뒤로 밀리면 S3 가 느린 동안 탈퇴한 회원이 이벤트를 계속 받는다
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
@Component
class WithdrawnSseCleanupAdapter(
    private val localSseDelivery: LocalSseDelivery,
) : WithdrawalCleanupPort {
    override fun cleanUp(userId: UUID) = localSseDelivery.closeAll(userId)
}
