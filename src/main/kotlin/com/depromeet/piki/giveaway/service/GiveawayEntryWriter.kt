package com.depromeet.piki.giveaway.service

import com.depromeet.piki.giveaway.domain.GiveawayEntry
import com.depromeet.piki.giveaway.repository.GiveawayEntryRepository
import com.depromeet.piki.user.service.UserService
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

// user 행을 잠근 뒤 쓴다. 탈퇴 cascade 도 같은 행을 잠가, 응모와 탈퇴가 겹쳐도 탈퇴한 사람의 응모 행이 남지 않는다(#776)
@Service
class GiveawayEntryWriter(
    private val giveawayEntryRepository: GiveawayEntryRepository,
    private val userService: UserService,
) {
    @Transactional
    fun save(entry: GiveawayEntry): GiveawayEntry {
        userService.findActiveByIdForUpdate(entry.userId)
        return giveawayEntryRepository.save(entry)
    }
}
