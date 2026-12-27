package com.depromeet.piki.metrics.dashboard

import java.time.LocalDate
import java.time.LocalDateTime

// 운영 통계 집계 전용 읽기 저장소. from·to 는 UTC 이고 구간은 [from, to) 다. 서비스가 조회 구간(KST)을 변환해 넘긴다.
// exclude=true 면 개발진(developers)을 뺀다.
interface MetricsRepository {
    fun countActiveUsersBefore(
        from: LocalDateTime,
        exclude: Boolean,
    ): Long

    fun countActiveUsersWithin(
        from: LocalDateTime,
        to: LocalDateTime,
        exclude: Boolean,
    ): Long

    fun countAllUsers(exclude: Boolean): Long

    fun countWithinByIdentityType(
        from: LocalDateTime,
        to: LocalDateTime,
        exclude: Boolean,
    ): Map<String, Long>

    fun countSignupsByProvider(
        from: LocalDateTime,
        to: LocalDateTime,
        exclude: Boolean,
    ): Map<String, Long>

    fun countGuestToMemberConversions(
        from: LocalDateTime,
        to: LocalDateTime,
        exclude: Boolean,
    ): Long

    fun countWishes(
        from: LocalDateTime,
        to: LocalDateTime,
        exclude: Boolean,
    ): Long

    fun countWishesBySource(
        from: LocalDateTime,
        to: LocalDateTime,
        exclude: Boolean,
    ): Pair<Long, Long>

    fun countActiveWishesBySource(exclude: Boolean): Pair<Long, Long>

    fun countParsingBySource(
        from: LocalDateTime,
        to: LocalDateTime,
    ): ParsingBySource

    fun countTournamentsCreated(
        from: LocalDateTime,
        to: LocalDateTime,
        exclude: Boolean,
    ): Long

    fun countTournamentParticipants(
        from: LocalDateTime,
        to: LocalDateTime,
        exclude: Boolean,
    ): Long

    fun countTournamentItems(
        from: LocalDateTime,
        to: LocalDateTime,
        exclude: Boolean,
    ): Long

    fun countTournamentCompleted(
        from: LocalDateTime,
        to: LocalDateTime,
        exclude: Boolean,
    ): Long

    fun countTournamentPlays(
        from: LocalDateTime,
        to: LocalDateTime,
        exclude: Boolean,
    ): Long

    fun countPushReachableUsers(exclude: Boolean): Long

    fun countSignupsInWindow(
        from: LocalDateTime,
        to: LocalDateTime,
        exclude: Boolean,
    ): Long

    fun countD1Returned(
        from: LocalDateTime,
        to: LocalDateTime,
        exclude: Boolean,
    ): Long

    fun dailyActiveUsers(
        fromDate: LocalDate,
        toDate: LocalDate,
        exclude: Boolean,
    ): List<MetricsSnapshot.DateCount>

    fun notificationsByType(
        from: LocalDateTime,
        to: LocalDateTime,
        exclude: Boolean,
    ): Map<String, Long>

    fun notificationReadApprox(
        from: LocalDateTime,
        to: LocalDateTime,
        exclude: Boolean,
    ): Pair<Long, Long>

    fun announcementDelivery(
        from: LocalDateTime,
        to: LocalDateTime,
    ): Triple<Long, Long, Long>

    fun hourlySignups(
        from: LocalDateTime,
        to: LocalDateTime,
        exclude: Boolean,
    ): Map<Int, Long>

    fun countCumulativeByProvider(
        asOf: LocalDateTime,
        exclude: Boolean,
    ): Map<String, Long>

    fun countWeeklyActiveUsers(
        fromDate: LocalDate,
        toDate: LocalDate,
        exclude: Boolean,
    ): Long

    fun countWithdrawals(
        from: LocalDateTime,
        to: LocalDateTime,
        exclude: Boolean,
    ): Long
}

// 파싱 출처별 집계 결과 — 위시(등록+새로고침) vs 토너먼트(전용 아이템), 각 READY/FAILED.
data class ParsingBySource(
    val wishReady: Long,
    val wishFailed: Long,
    val tournamentReady: Long,
    val tournamentFailed: Long,
)
