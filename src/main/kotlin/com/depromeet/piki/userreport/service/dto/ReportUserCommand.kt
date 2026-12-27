package com.depromeet.piki.userreport.service.dto

import com.depromeet.piki.userreport.domain.ReportReason
import java.util.UUID

data class ReportUserCommand(
    val reporterId: UUID,
    val reportedId: UUID,
    val reason: ReportReason,
    val detail: String?,
)
