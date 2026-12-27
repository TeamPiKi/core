package com.depromeet.piki.metrics.milestone

interface UserMilestoneRepository {
    // 임계값을 처음 claim 할 때만 true 다
    fun tryClaim(threshold: Long): Boolean

    fun release(threshold: Long)
}
