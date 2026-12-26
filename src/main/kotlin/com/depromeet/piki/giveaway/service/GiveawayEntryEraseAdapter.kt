package com.depromeet.piki.giveaway.service

import com.depromeet.piki.giveaway.repository.GiveawayEntryRepository
import com.depromeet.piki.user.service.WithdrawnDataErasePort
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class GiveawayEntryEraseAdapter(
    private val giveawayEntryRepository: GiveawayEntryRepository,
) : WithdrawnDataErasePort {
    // 재가입은 새 userId 라 남겨 두면 두 번 응모할 수 있다
    override fun erase(userId: UUID): Int = giveawayEntryRepository.hardDeleteByUserId(userId)
}
