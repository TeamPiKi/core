package com.depromeet.piki.announcement.service

import com.depromeet.piki.announcement.domain.Announcement
import com.depromeet.piki.announcement.domain.AnnouncementCursor
import com.depromeet.piki.announcement.domain.AnnouncementException
import com.depromeet.piki.announcement.repository.AnnouncementRepository
import com.depromeet.piki.announcement.service.dto.AnnouncementPageResult
import com.depromeet.piki.announcement.service.dto.ListSentAnnouncementsQuery
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

// 유저용 공지 조회(#556) — 발송 완료(SENT)된 공지만 노출한다. 작성·발송은 admin 이, 조회는 여기서.
@Service
class AnnouncementQueryService(
    private val announcementRepository: AnnouncementRepository,
) {
    // 단건(딥링크 착지). SENT 가 아니거나 없으면 404 — 미발송 공지의 존재를 노출하지 않는다.
    @Transactional(readOnly = true)
    fun getSent(id: Long): Announcement =
        announcementRepository.findByIdAndStatus(id, Announcement.STATUS_SENT)
            ?: throw AnnouncementException.notFound()

    // 목록(공지사항 페이지) — SENT 만 발송순(sentAt desc, 동시각 tie-breaker id desc), 커서 페이지네이션.
    // 정렬 키를 id 가 아니라 sentAt 으로 둔다 — 예약 발송으로 등록순(id)과 발송순이 어긋나도 목록이 실제 발송순을 따르게.
    // size+1 을 조회해 hasNext 를 판정하고, 초과분을 잘라 다음 커서(마지막 항목의 sentAt·id)를 만든다.
    @Transactional(readOnly = true)
    fun listSent(query: ListSentAnnouncementsQuery): AnnouncementPageResult {
        val pageSize = query.size.coerceIn(1, MAX_PAGE_SIZE)
        val rows =
            query.cursor
                ?.let {
                    announcementRepository.findNextByStatusAndSentAtCursor(Announcement.STATUS_SENT, it.sentAt, it.id, pageSize + 1)
                }
                ?: announcementRepository.findByStatusOrderBySentAtDescIdDesc(Announcement.STATUS_SENT, pageSize + 1)
        val hasNext = rows.size > pageSize
        val items = if (hasNext) rows.dropLast(1) else rows
        val nextCursor =
            items.lastOrNull()
                ?.takeIf { hasNext }
                ?.let { AnnouncementCursor(sentAt = requireNotNull(it.sentAt) { "SENT 공지에 sentAt 이 없다" }, id = it.getId()) }
        return AnnouncementPageResult(items = items, nextCursor = nextCursor, hasNext = hasNext)
    }

    companion object {
        const val DEFAULT_PAGE_SIZE = 20
        const val MAX_PAGE_SIZE = 50
    }
}
