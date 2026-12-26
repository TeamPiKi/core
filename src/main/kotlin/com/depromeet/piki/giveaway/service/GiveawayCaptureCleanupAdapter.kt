package com.depromeet.piki.giveaway.service

import com.depromeet.piki.common.storage.ImageStorage
import com.depromeet.piki.giveaway.domain.GiveawayCaptureKey
import com.depromeet.piki.user.service.WithdrawalCleanupPort
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class GiveawayCaptureCleanupAdapter(
    private val imageStorage: ImageStorage,
) : WithdrawalCleanupPort {
    override fun cleanUp(userId: UUID) = imageStorage.deleteByPrefix(GiveawayCaptureKey.prefixOf(userId))
}
