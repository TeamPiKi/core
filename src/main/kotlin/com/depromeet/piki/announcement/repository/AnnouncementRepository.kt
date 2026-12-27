package com.depromeet.piki.announcement.repository

import com.depromeet.piki.announcement.domain.Announcement
import org.springframework.data.domain.Page
import java.time.LocalDateTime

interface AnnouncementRepository {
    fun save(announcement: Announcement): Announcement

    fun delete(announcement: Announcement)

    fun findById(id: Long): Announcement?

    fun findByIdForUpdate(id: Long): Announcement?

    fun findByIdAndStatus(
        id: Long,
        status: String,
    ): Announcement?

    fun findPageOrderByCreatedAtDesc(
        page: Int,
        size: Int,
    ): Page<Announcement>

    fun findByStatusOrderBySentAtDescIdDesc(
        status: String,
        limit: Int,
    ): List<Announcement>

    fun findNextByStatusAndSentAtCursor(
        status: String,
        sentAt: LocalDateTime,
        id: Long,
        limit: Int,
    ): List<Announcement>

    fun findByStatusAndScheduledAtLessThanEqual(
        status: String,
        scheduledAt: LocalDateTime,
    ): List<Announcement>
}
