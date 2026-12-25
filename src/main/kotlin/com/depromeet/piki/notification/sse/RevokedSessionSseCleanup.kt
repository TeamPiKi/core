package com.depromeet.piki.notification.sse

import com.depromeet.piki.auth.service.SessionRevocationCleanup
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class RevokedSessionSseCleanup(
    private val localSseDelivery: LocalSseDelivery,
) : SessionRevocationCleanup {
    override fun cleanUp(userId: UUID) = localSseDelivery.closeAll(userId)
}
