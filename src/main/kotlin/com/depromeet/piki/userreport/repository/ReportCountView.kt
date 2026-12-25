package com.depromeet.piki.userreport.repository

import java.util.UUID

interface ReportCountView {
    val reportedId: UUID

    val count: Long
}
