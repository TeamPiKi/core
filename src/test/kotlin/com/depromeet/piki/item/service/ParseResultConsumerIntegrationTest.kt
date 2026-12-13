package com.depromeet.piki.item.service

import ch.qos.logback.classic.Level
import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.depromeet.piki.item.domain.ParseRequestStatus
import com.depromeet.piki.product.domain.ProductLink
import com.depromeet.piki.support.IntegrationTestSupport
import com.depromeet.piki.support.deleteWishDataOf
import com.depromeet.piki.support.latestParseRequestIdOf
import com.depromeet.piki.support.parseRequestStatusOf
import com.depromeet.piki.support.uuidToBytes
import com.depromeet.piki.support.wishItemIdOf
import com.depromeet.piki.user.domain.IdentityType
import com.depromeet.piki.user.domain.User
import com.depromeet.piki.user.repository.UserJpaRepository
import com.depromeet.piki.wishlist.domain.Wish
import com.depromeet.piki.wishlist.service.WishPersistenceService
import com.depromeet.piki.wishlist.service.dto.RegisterWishFromUrlCommand
import org.awaitility.Awaitility.await
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.data.domain.Range
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.data.redis.core.script.DefaultRedisScript
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.support.TransactionTemplate
import java.time.Duration
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ParseResultConsumerIntegrationTest : IntegrationTestSupport() {
    @Autowired private lateinit var wishPersistenceService: WishPersistenceService

    @Autowired private lateinit var userJpaRepository: UserJpaRepository

    @Autowired private lateinit var transactionTemplate: TransactionTemplate

    @Autowired private lateinit var redis: StringRedisTemplate

    @Autowired private lateinit var jdbcTemplate: JdbcTemplate

    @Test
    fun `결과 스트림에 성공 결과가 오면 요청이 성공으로 닫히고 위시에 상품이 채워진다`() {
        val userId = newMember()
        val wish = registerWish(userId, "https://www.musinsa.com/products/8400001")

        publishResult(
            mapOf(
                "requestId" to jdbcTemplate.latestParseRequestIdOf(wish.slot).toString(),
                "code" to "OK",
                "name" to "스트림 상품",
                "currentPrice" to "12000",
                "currency" to "KRW",
                "imageUrl" to "https://img.example.com/s.png",
            ),
        )

        await().atMost(TIMEOUT).until { jdbcTemplate.parseRequestStatusOf(wish.slot) == ParseRequestStatus.SUCCEEDED }
        assertNotNull(jdbcTemplate.wishItemIdOf(wish.getId()))
        deleteMemberData(userId)
    }

    @Test
    fun `성공 결과에 실린 규칙 자리 이름으로 그 자리가 마지막으로 읽힌 때를 채우고 모르는 이름은 무시한다`() {
        val userId = newMember()
        val wish = registerWish(userId, "https://www.musinsa.com/products/8400009")
        val sourceId = "a1b2c3d4e5f60718"
        jdbcTemplate.update(
            "INSERT INTO extraction_rule_sources (source_id, extraction_rule_id, created_at) VALUES (?, 999999, NOW(6))",
            sourceId,
        )
        try {
            publishResult(
                mapOf(
                    "requestId" to jdbcTemplate.latestParseRequestIdOf(wish.slot).toString(),
                    "code" to "OK",
                    "name" to "스트림 상품",
                    "currentPrice" to "12000",
                    "imageUrl" to "https://img.example.com/s.png",
                    "ruleSourceIds" to "$sourceId ffffffffffffffff",
                ),
            )

            await().atMost(TIMEOUT).until {
                jdbcTemplate.queryForObject(
                    "SELECT last_read_at IS NOT NULL FROM extraction_rule_sources WHERE source_id = ?",
                    Boolean::class.java,
                    sourceId,
                )
            }
            assertEquals(ParseRequestStatus.SUCCEEDED, jdbcTemplate.parseRequestStatusOf(wish.slot))
        } finally {
            jdbcTemplate.update("DELETE FROM extraction_rule_sources WHERE source_id = ?", sourceId)
            deleteMemberData(userId)
        }
    }

    @Test
    fun `결과 스트림에 실패 code 가 오면 요청이 실패로 닫힌다`() {
        val userId = newMember()
        val wish = registerWish(userId, "https://www.musinsa.com/products/8400002")

        val requestId = jdbcTemplate.latestParseRequestIdOf(wish.slot).toString()

        publishResult(mapOf("requestId" to requestId, "code" to "BLOCKED_DOMAIN"))

        await().atMost(TIMEOUT).until { jdbcTemplate.parseRequestStatusOf(wish.slot) == ParseRequestStatus.FAILED }
        assertNull(jdbcTemplate.wishItemIdOf(wish.getId()))
        deleteMemberData(userId)
    }

    @Test
    fun `code 가 없는 결과는 성공으로 보지 않고 요청을 실패로 닫는다`() {
        val userId = newMember()
        val wish = registerWish(userId, "https://www.musinsa.com/products/8400003")

        val requestId = jdbcTemplate.latestParseRequestIdOf(wish.slot).toString()

        publishResult(mapOf("requestId" to requestId, "name" to "code 없는 상품", "currentPrice" to "1000"))

        await().atMost(TIMEOUT).until { jdbcTemplate.parseRequestStatusOf(wish.slot) == ParseRequestStatus.FAILED }
        deleteMemberData(userId)
    }

    @Test
    fun `성공 결과의 가격이 음수면 요청을 추출 품질 실패로 닫는다`() {
        val userId = newMember()
        val wish = registerWish(userId, "https://www.musinsa.com/products/8400009")
        val requestId = jdbcTemplate.latestParseRequestIdOf(wish.slot)
        val resultLogs = ListAppender<ILoggingEvent>().apply { start() }
        val resultLogger = LoggerFactory.getLogger(ItemParseResultRecorder::class.java) as Logger
        resultLogger.addAppender(resultLogs)
        try {
            publishResult(
                mapOf(
                    "requestId" to requestId.toString(),
                    "code" to "OK",
                    "name" to "음수 가격 상품",
                    "currentPrice" to "-1",
                ),
            )

            await().atMost(TIMEOUT).until { jdbcTemplate.parseRequestStatusOf(wish.slot) == ParseRequestStatus.FAILED }
            val expected = "item.parse.result request=$requestId result=failed reason=extract_quality"
            await().atMost(TIMEOUT).until { resultLogs.list.any { it.formattedMessage.startsWith(expected) } }
            assertNull(jdbcTemplate.wishItemIdOf(wish.getId()))
        } finally {
            resultLogger.detachAppender(resultLogs)
            deleteMemberData(userId)
        }
    }

    @Test
    fun `처리한 결과는 대기 목록과 스트림에서 모두 지운다`() {
        val userId = newMember()
        val wish = registerWish(userId, "https://www.musinsa.com/products/8400004")
        val requestId = jdbcTemplate.latestParseRequestIdOf(wish.slot).toString()

        publishResult(mapOf("requestId" to requestId, "code" to "BLOCKED_DOMAIN"))

        await().atMost(TIMEOUT).until { jdbcTemplate.parseRequestStatusOf(wish.slot) == ParseRequestStatus.FAILED }
        await().atMost(TIMEOUT).until { pendingCount() == 0L && streamEntriesOf(requestId).isEmpty() }
        assertEquals(0L, pendingCount())
        assertEquals(emptyList(), streamEntriesOf(requestId))
        deleteMemberData(userId)
    }

    @Test
    fun `결과 스트림이 통째로 사라져도 소비자가 그룹을 다시 만들어 이어서 반영한다`() {
        val userId = newMember()
        val wish = registerWish(userId, "https://www.musinsa.com/products/8400008")
        redis.delete(ParseResultMessage.STREAM)
        await().atMost(TIMEOUT).until { redis.hasKey(ParseResultMessage.STREAM) }

        val requestId = jdbcTemplate.latestParseRequestIdOf(wish.slot).toString()

        publishResult(mapOf("requestId" to requestId, "code" to "BLOCKED_DOMAIN"))

        await().atMost(TIMEOUT).until { jdbcTemplate.parseRequestStatusOf(wish.slot) == ParseRequestStatus.FAILED }
        deleteMemberData(userId)
    }

    @Test
    fun `다른 소비자가 꺼낸 뒤 확인 응답 없이 사라진 결과를 이어받아 반영한다`() {
        val userId = newMember()
        val wish = registerWish(userId, "https://www.musinsa.com/products/8400005")
        val requestId = jdbcTemplate.latestParseRequestIdOf(wish.slot).toString()
        takeWithoutAcknowledging(mapOf("requestId" to requestId, "code" to "BLOCKED_DOMAIN"))

        await().atMost(TIMEOUT).until { jdbcTemplate.parseRequestStatusOf(wish.slot) == ParseRequestStatus.FAILED }
        await().atMost(TIMEOUT).until { streamEntriesOf(requestId).isEmpty() }
        deleteMemberData(userId)
    }

    @Test
    fun `전달 한도를 넘긴 결과는 에러 로그를 남기고 대기 목록과 스트림에서 지운다`() {
        val requestId = "9${System.nanoTime()}"
        val abandonedLogs = ListAppender<ILoggingEvent>().apply { start() }
        val abandonedLogger = LoggerFactory.getLogger(ParseResultExhaustedHandler::class.java) as Logger
        abandonedLogger.addAppender(abandonedLogs)
        try {
            val fields = mapOf("requestId" to requestId, "code" to "OK", "name" to "포기한 상품")
            takeWithoutAcknowledging(fields, ADD_AND_EXHAUST)

            val expected = "request=$requestId deliveries=$MAX_DELIVERIES"
            await().atMost(TIMEOUT).until { abandonedLogs.list.any { it.formattedMessage.contains(expected) } }
            val logged = abandonedLogs.list.first { it.formattedMessage.contains(expected) }
            assertEquals(Level.ERROR, logged.level)
            assertTrue(logged.formattedMessage.startsWith("item.parse.abandoned message="))
            assertTrue(logged.formattedMessage.contains("name=포기한 상품"))
            await().atMost(TIMEOUT).until { pendingCount() == 0L && streamEntriesOf(requestId).isEmpty() }
        } finally {
            abandonedLogger.detachAppender(abandonedLogs)
        }
    }

    @Test
    fun `요청 번호가 없는 결과는 에러 알림에 걸리는 이름으로 로그를 남긴다`() {
        val malformedLogs = ListAppender<ILoggingEvent>().apply { start() }
        val consumerLogger = LoggerFactory.getLogger(ParseResultConsumer::class.java) as Logger
        consumerLogger.addAppender(malformedLogs)
        try {
            val messageId = redis.opsForStream<String, String>().add(ParseResultMessage.STREAM, mapOf("code" to "OK"))

            val expected = "item.parse.malformed message=$messageId"
            await().atMost(TIMEOUT).until { malformedLogs.list.any { it.formattedMessage.startsWith(expected) } }
            val logged = malformedLogs.list.first { it.formattedMessage.startsWith(expected) }
            assertEquals(Level.ERROR, logged.level)
        } finally {
            consumerLogger.detachAppender(malformedLogs)
        }
    }

    // 추가와 꺼내기를 한 스크립트로 묶어 살아 있는 소비자가 먼저 읽지 못하게 한다
    private fun takeWithoutAcknowledging(
        fields: Map<String, String>,
        script: String = ADD_AND_TAKE,
    ) {
        redis.execute(
            DefaultRedisScript(script, String::class.java),
            listOf(ParseResultMessage.STREAM),
            ParseResultMessage.GROUP,
            "gone-${UUID.randomUUID()}",
            *fields.flatMap { (field, value) -> listOf(field, value) }.toTypedArray(),
        )
    }

    private fun publishResult(fields: Map<String, String>) {
        redis.opsForStream<String, String>().add(ParseResultMessage.STREAM, fields)
    }

    private fun streamEntriesOf(requestId: String): List<Map<String, String>> =
        redis
            .opsForStream<String, String>()
            .range(ParseResultMessage.STREAM, Range.unbounded())
            .orEmpty()
            .map { it.value }
            .filter { it["requestId"] == requestId }

    private fun pendingCount(): Long =
        redis
            .opsForStream<String, String>()
            .pending(ParseResultMessage.STREAM, ParseResultMessage.GROUP)
            ?.totalPendingMessages ?: 0L

    private fun registerWish(
        userId: UUID,
        url: String,
    ): Wish =
        transactionTemplate.execute {
            wishPersistenceService.persist(RegisterWishFromUrlCommand(userId, ProductLink.parse(url))).wish
        } ?: error("위시를 등록하지 못했다")

    private fun deleteMemberData(userId: UUID) {
        jdbcTemplate.deleteWishDataOf(userId)
        jdbcTemplate.update("DELETE FROM users WHERE id = ?", uuidToBytes(userId))
    }

    private fun newMember(): UUID {
        val userId = UUID.randomUUID()
        userJpaRepository.save(
            User(
                id = userId,
                nickname = "곰${userId.toString().take(5)}",
                profileImage = "https://cdn.example.com/p.jpg",
                identityType = IdentityType.MEMBER,
            ),
        )
        return userId
    }

    companion object {
        private const val ADD_AND_TAKE =
            "local id = redis.call('XADD', KEYS[1], '*', unpack(ARGV, 3)) " +
                "redis.call('XREADGROUP', 'GROUP', ARGV[1], ARGV[2], 'STREAMS', KEYS[1], '>') " +
                "return id"

        // event-publication.properties 의 redis-streams.reclaim.max-deliveries
        private const val MAX_DELIVERIES = 6

        // 꺼낸 뒤 전달 횟수를 한도로 올려 다음 이어받기에서 포기하게 한다
        private const val ADD_AND_EXHAUST =
            "local id = redis.call('XADD', KEYS[1], '*', unpack(ARGV, 3)) " +
                "redis.call('XREADGROUP', 'GROUP', ARGV[1], ARGV[2], 'STREAMS', KEYS[1], '>') " +
                "redis.call('XCLAIM', KEYS[1], ARGV[1], ARGV[2], 0, id, 'RETRYCOUNT', $MAX_DELIVERIES, 'JUSTID') " +
                "return id"
        private val TIMEOUT = Duration.ofSeconds(5)
    }
}
