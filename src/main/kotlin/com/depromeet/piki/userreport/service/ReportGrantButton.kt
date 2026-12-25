package com.depromeet.piki.userreport.service

import java.util.UUID

/** 신고 알림 버튼이 싣는 custom_id. 이미 게시된 알림의 버튼도 눌리므로 형식을 바꾸면 옛 알림이 끊긴다. */
object ReportGrantButton {
    const val PREFIX = "report-grant"
    private const val ARG_SEPARATOR = ":"

    fun customIdOf(
        env: String,
        reportedId: UUID,
    ): String = "$PREFIX$ARG_SEPARATOR$env$ARG_SEPARATOR$reportedId"

    /** prefix 를 뗀 인자를 환경과 신고된 사용자로 나눈다. 버튼을 누른 쪽이 보낸 값이라 대상은 검증 전 원문이다. */
    fun parse(argument: String): Target? {
        val parts = argument.split(ARG_SEPARATOR)
        if (parts.size != 2) return null
        return Target(env = parts[0], rawReportedId = parts[1])
    }

    data class Target(
        val env: String,
        val rawReportedId: String,
    )
}
