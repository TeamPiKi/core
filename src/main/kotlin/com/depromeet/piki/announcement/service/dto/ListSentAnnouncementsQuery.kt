package com.depromeet.piki.announcement.service.dto

import com.depromeet.piki.announcement.domain.AnnouncementCursor

data class ListSentAnnouncementsQuery(
    val cursor: AnnouncementCursor?,
    val size: Int,
)
