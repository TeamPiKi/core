package com.depromeet.piki.announcement.service.dto

import com.depromeet.piki.announcement.domain.Announcement
import com.depromeet.piki.announcement.domain.AnnouncementCursor

// 커서 페이지 결과 — 컨트롤러가 ApiResponseBody(data + pageResponse)로 펼친다.
data class AnnouncementPageResult(
    val items: List<Announcement>,
    val nextCursor: AnnouncementCursor?,
    val hasNext: Boolean,
)
