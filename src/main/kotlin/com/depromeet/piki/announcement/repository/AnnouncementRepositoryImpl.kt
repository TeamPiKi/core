package com.depromeet.piki.announcement.repository

import com.depromeet.piki.announcement.domain.Announcement
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository
import java.time.LocalDateTime

@Repository
class AnnouncementRepositoryImpl(
    private val announcementJpaRepository: AnnouncementJpaRepository,
) : AnnouncementRepository {
    override fun save(announcement: Announcement): Announcement = announcementJpaRepository.save(announcement)

    override fun delete(announcement: Announcement) {
        announcementJpaRepository.delete(announcement)
    }

    override fun findById(id: Long): Announcement? = announcementJpaRepository.findByIdOrNull(id)

    override fun findByIdForUpdate(id: Long): Announcement? = announcementJpaRepository.findByIdForUpdate(id)

    override fun findByIdAndStatus(
        id: Long,
        status: String,
    ): Announcement? =
        announcementJpaRepository.findByIdAndStatus(id, status)

    override fun findPageOrderByCreatedAtDesc(
        page: Int,
        size: Int,
    ): Page<Announcement> =
        announcementJpaRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(page, size))

    override fun findByStatusOrderBySentAtDescIdDesc(
        status: String,
        limit: Int,
    ): List<Announcement> =
        announcementJpaRepository.findByStatusOrderBySentAtDescIdDesc(status, PageRequest.of(0, limit))

    override fun findNextByStatusAndSentAtCursor(
        status: String,
        sentAt: LocalDateTime,
        id: Long,
        limit: Int,
    ): List<Announcement> =
        announcementJpaRepository.findNextByStatusAndSentAtCursor(status, sentAt, id, PageRequest.of(0, limit))

    override fun findByStatusAndScheduledAtLessThanEqual(
        status: String,
        scheduledAt: LocalDateTime,
    ): List<Announcement> =
        announcementJpaRepository.findByStatusAndScheduledAtLessThanEqual(status, scheduledAt)
}
