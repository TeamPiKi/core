package com.depromeet.piki.auth.service

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.depromeet.piki.auth.infrastructure.oauth.OAuthProvider
import com.depromeet.piki.auth.infrastructure.oauth.OAuthUserInfo
import com.depromeet.piki.auth.service.dto.ResolveSocialUserCommand
import com.depromeet.piki.support.IntegrationTestSupport
import com.depromeet.piki.support.runningQueries
import com.depromeet.piki.support.uuidToBytes
import com.depromeet.piki.tournament.domain.Tournament
import com.depromeet.piki.tournament.domain.TournamentUser
import com.depromeet.piki.tournament.repository.TournamentJpaRepository
import com.depromeet.piki.tournament.repository.TournamentUserJpaRepository
import com.depromeet.piki.user.domain.IdentityType
import com.depromeet.piki.user.domain.User
import com.depromeet.piki.user.repository.UserDetailRepository
import com.depromeet.piki.user.repository.UserJpaRepository
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import java.time.Duration
import java.time.LocalDateTime
import java.util.Collections
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

// 동시 첫 로그인 race 검증. @Transactional 자동 롤백을 쓰지 않는다 — 별도 트랜잭션 동시 진행이
// 시뮬레이션의 본질이라(REQUIRED mutation 이 각자 커밋돼야 충돌이 재현된다), 격리된 socialId 를 쓰고
// 끝에서 만든 행을 직접 정리한다. (CLAUDE.md "동시성·시간 의존 통합 테스트" 분류)
class SocialAccountConcurrencyIntegrationTest : IntegrationTestSupport() {
    @Autowired
    private lateinit var socialAccountService: SocialAccountService

    @Autowired
    private lateinit var userDetailRepository: UserDetailRepository

    @Autowired
    private lateinit var jdbcTemplate: JdbcTemplate

    @Autowired
    private lateinit var userJpaRepository: UserJpaRepository

    @Autowired
    private lateinit var tournamentJpaRepository: TournamentJpaRepository

    @Autowired
    private lateinit var tournamentUserJpaRepository: TournamentUserJpaRepository

    @Autowired
    private lateinit var transactionManager: PlatformTransactionManager

    @Test
    fun `같은 소셜로 동시 첫 로그인해도 한 user 로 합류하고 500 이 터지지 않는다`() {
        val socialId = "concurrent-${UUID.randomUUID()}"
        val userInfo = OAuthUserInfo(OAuthProvider.GOOGLE, socialId, null)
        val threadCount = 4
        val pool = Executors.newFixedThreadPool(threadCount)
        val ready = CountDownLatch(threadCount)
        val start = CountDownLatch(1)
        val resolvedIds = Collections.synchronizedList(mutableListOf<UUID>())
        val errors = Collections.synchronizedList(mutableListOf<Throwable>())

        try {
            repeat(threadCount) {
                pool.submit {
                    ready.countDown()
                    start.await()
                    runCatching { socialAccountService.resolveUser(ResolveSocialUserCommand(userInfo, currentUserId = null)).id }
                        .onSuccess { resolvedIds.add(it) }
                        .onFailure { errors.add(it) }
                }
            }
            // 모든 스레드가 시작 게이트에 도달했는지 강제 검증 — 안 하면 느린 CI 에서 일부가 준비 전에
            // start 가 풀려 동시성이 약해지고 race 가 거짓양성으로 통과할 수 있다.
            assertTrue(ready.await(5, TimeUnit.SECONDS), "모든 스레드가 시작 게이트에 준비돼야 한다")
            start.countDown() // 동시 출발
            pool.shutdown()
            assertTrue(pool.awaitTermination(15, TimeUnit.SECONDS), "동시 작업이 시간 내 끝나야 한다")

            assertEquals(emptyList(), errors.map { it.message }, "동시 첫 로그인에서 예외(500)가 나면 안 된다")
            assertEquals(threadCount, resolvedIds.size, "모든 요청이 user 를 받아야 한다")
            assertEquals(1, resolvedIds.toSet().size, "모든 동시 요청이 같은 user 로 합류해야 한다")

            val linked = userDetailRepository.findByProviderAndSocialId(OAuthProvider.GOOGLE.name, socialId)
            assertNotNull(linked, "소셜 연결이 정확히 하나 남아야 한다")
            assertEquals(resolvedIds.first(), linked.getIdOrNull(), "합류된 user 가 연결의 주인과 같아야 한다")
        } finally {
            // @Transactional 자동 롤백이 없으므로 만든 행을 직접 정리 (social_id 문자열로 삭제 → UUID 바이너리 바인딩 회피)
            jdbcTemplate.update(
                "DELETE FROM users WHERE id IN (SELECT user_id FROM user_details WHERE social_id = ?)",
                socialId,
            )
            jdbcTemplate.update("DELETE FROM user_details WHERE social_id = ?", socialId)
        }
    }

    // 회원의 참여는 게스트 행을 옮기는 UPDATE 가 시작된 뒤에 커밋한다. 점유 목록을 이미 읽은 뒤라 첫 시도가 반드시 충돌한다
    @Test
    fun `게스트 플레이를 옮기는 도중 회원이 같은 토너먼트에 참여하면 다시 시도해 나머지 토너먼트를 옮긴다`() {
        val userInfo = OAuthUserInfo(OAuthProvider.GOOGLE, "takeover-${UUID.randomUUID()}", null)
        val memberId = socialAccountService.resolveUser(ResolveSocialUserCommand(userInfo, currentUserId = null)).id
        val guestId = UUID.randomUUID()
        userJpaRepository.save(
            User(id = guestId, nickname = "승계게스트", profileImage = "https://cdn.example.com/g.jpg", identityType = IdentityType.GUEST),
        )
        val (contestedId, otherId) = List(2) { tournamentJpaRepository.save(inviteOpenTournament()).getId() }
        val guestRows = listOf(contestedId, otherId).map { tournamentUserJpaRepository.save(TournamentUser(it, guestId)).getId() }
        val logs = ListAppender<ILoggingEvent>().apply { start() }
        val logger = LoggerFactory.getLogger(SocialAccountService::class.java) as Logger
        logger.addAppender(logs)
        val joiner = Executors.newSingleThreadExecutor()
        try {
            val memberJoined = CountDownLatch(1)
            val joining =
                joiner.submit {
                    TransactionTemplate(transactionManager).executeWithoutResult {
                        tournamentUserJpaRepository.saveAndFlush(TournamentUser(contestedId, memberId))
                        memberJoined.countDown()
                        await().atMost(Duration.ofSeconds(5)).until { jdbcTemplate.runningQueries("%update tournament_users%") > 0 }
                    }
                }
            assertTrue(memberJoined.await(5, TimeUnit.SECONDS), "회원의 참여가 먼저 들어가야 한다")

            assertEquals(memberId, socialAccountService.resolveUser(ResolveSocialUserCommand(userInfo, currentUserId = guestId)).id)
            joining.get(5, TimeUnit.SECONDS)

            val (contestedGuestRow, otherRow) = guestRows.map { tournamentUserJpaRepository.findById(it).orElseThrow() }
            assertEquals(memberId, otherRow.userId, "경합과 무관한 토너먼트는 회원에게 넘어와야 한다")
            assertEquals(guestId, contestedGuestRow.userId)
            assertNotNull(contestedGuestRow.deletedAt, "회원이 참여한 토너먼트의 게스트 행은 접혀야 한다")
            assertEquals(1, logs.list.count { "참여 경합 → 재시도" in it.formattedMessage })
        } finally {
            joiner.shutdownNow()
            logger.detachAppender(logs)
            listOf(contestedId, otherId).forEach {
                jdbcTemplate.update("DELETE FROM tournament_users WHERE tournament_id = ?", it)
                jdbcTemplate.update("DELETE FROM tournaments WHERE id = ?", it)
            }
            jdbcTemplate.update("DELETE FROM user_details WHERE user_id = ?", uuidToBytes(memberId))
            listOf(memberId, guestId).forEach { jdbcTemplate.update("DELETE FROM users WHERE id = ?", uuidToBytes(it)) }
        }
    }

    private fun inviteOpenTournament() =
        Tournament(
            ownerTournamentUserId = 0L,
            name = "승계 경합",
            inviteCode = UUID.randomUUID().toString().take(6),
            inviteExpiresAt = LocalDateTime.now().plusHours(1),
        )
}
