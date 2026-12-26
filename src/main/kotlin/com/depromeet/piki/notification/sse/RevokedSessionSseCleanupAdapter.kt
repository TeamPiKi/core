package com.depromeet.piki.notification.sse

import com.depromeet.piki.auth.service.SessionRevocationCleanupPort
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class RevokedSessionSseCleanupAdapter(
    private val localSseDelivery: LocalSseDelivery,
) : SessionRevocationCleanupPort {
    override fun cleanUp(userId: UUID) = localSseDelivery.closeAll(userId)
}
