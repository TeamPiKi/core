package com.depromeet.piki.metrics.milestone

interface UserMilestoneRepository {
    fun tryClaim(threshold: Long): Boolean

    fun release(threshold: Long)
}
