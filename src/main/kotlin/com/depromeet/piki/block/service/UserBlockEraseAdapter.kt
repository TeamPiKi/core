package com.depromeet.piki.block.service

import com.depromeet.piki.block.repository.UserBlockRepository
import com.depromeet.piki.user.service.WithdrawnDataErasePort
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class UserBlockEraseAdapter(
    private val userBlockRepository: UserBlockRepository,
) : WithdrawnDataErasePort {
    // 나를 향한 차단을 남기면 남의 차단 목록에 탈퇴자가 남는다
    override fun erase(userId: UUID): Int = userBlockRepository.hardDeleteAllInvolving(userId)
}
