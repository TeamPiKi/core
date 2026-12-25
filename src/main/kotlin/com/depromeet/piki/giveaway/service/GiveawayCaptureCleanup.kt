package com.depromeet.piki.giveaway.service

import com.depromeet.piki.common.storage.ImageStorage
import com.depromeet.piki.giveaway.domain.GiveawayCaptureKey
import com.depromeet.piki.user.service.WithdrawalCleanup
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class GiveawayCaptureCleanup(
    private val imageStorage: ImageStorage,
) : WithdrawalCleanup {
    override fun cleanUp(userId: UUID) = imageStorage.deleteByPrefix(GiveawayCaptureKey.prefixOf(userId))
}
