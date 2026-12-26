package com.depromeet.piki.user.controller

import com.depromeet.piki.auth.infrastructure.jwt.JwtProvider
import com.depromeet.piki.auth.service.WithdrawnTokenCleanupAdapter
import com.depromeet.piki.giveaway.domain.GiveawayCaptureKey
import com.depromeet.piki.notification.sse.LocalSseDelivery
import com.depromeet.piki.notification.sse.SseEmitterRegistry
import com.depromeet.piki.notification.sse.WithdrawnSseCleanupAdapter
import com.depromeet.piki.support.IntegrationTestSupport
import com.depromeet.piki.support.StubImageStorage
import com.depromeet.piki.support.uuidToBytes
import com.depromeet.piki.user.domain.IdentityType
import com.depromeet.piki.user.service.DefaultProfileImages
import com.depromeet.piki.user.service.WithdrawalCleanupPort
import com.depromeet.piki.user.service.WithdrawalService
import jakarta.persistence.EntityManager
import jakarta.persistence.PersistenceContext
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.core.annotation.AnnotationAwareOrderComparator
import org.springframework.http.HttpHeaders
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.context.WebApplicationContext
import java.util.UUID
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Transactional
class WithdrawalIntegrationTest : IntegrationTestSupport() {
    @Autowired
    private lateinit var webApplicationContext: WebApplicationContext

    @Autowired
    private lateinit var jdbcTemplate: JdbcTemplate

    @Autowired
    private lateinit var jwtProvider: JwtProvider

    @Autowired
    private lateinit var stubImageStorage: StubImageStorage

    @Autowired
    private lateinit var withdrawalService: WithdrawalService

    @Autowired
    private lateinit var defaultProfileImages: DefaultProfileImages

    @Autowired
    private lateinit var stubWithdrawnTokenStore: com.depromeet.piki.support.StubWithdrawnTokenStore

    @Autowired
    private lateinit var stubRefreshTokenStore: com.depromeet.piki.support.StubRefreshTokenStore

    @Autowired
    private lateinit var meterRegistry: io.micrometer.core.instrument.MeterRegistry

    @Autowired
    private lateinit var withdrawalCleanupPorts: List<WithdrawalCleanupPort>

    @Autowired
    private lateinit var localSseDelivery: LocalSseDelivery

    @Autowired
    private lateinit var sseEmitterRegistry: SseEmitterRegistry

    @PersistenceContext
    private lateinit var entityManager: EntityManager

    private fun mockMvc(): MockMvc =
        MockMvcBuilders
            .webAppContextSetup(webApplicationContext)
            .apply<DefaultMockMvcBuilder>(springSecurity())
            .build()

    private fun token(
        userId: UUID,
        identityType: IdentityType,
    ): String = jwtProvider.generateAccessToken(userId, identityType)

    private fun insertUser(
        userId: UUID,
        nickname: String,
        identityType: IdentityType,
    ) {
        jdbcTemplate.update(
            "INSERT INTO users (id, nickname, profile_image, identity_type, created_at, updated_at) " +
                "VALUES (?, ?, ?, ?, NOW(6), NOW(6))",
            uuidToBytes(userId),
            nickname,
            "https://example.com/img.png",
            identityType.name,
        )
    }

    private fun insertUserDetail(userId: UUID) {
        jdbcTemplate.update(
            "INSERT INTO user_details (user_id, provider, social_id, created_at, updated_at) " +
                "VALUES (?, ?, ?, NOW(6), NOW(6))",
            uuidToBytes(userId),
            "KAKAO",
            "social_${userId.toString().take(8)}",
        )
    }

    private fun insertUserDevice(userId: UUID) {
        jdbcTemplate.update(
            "INSERT INTO user_devices (user_id, device_id, fcm_token, created_at, updated_at) " +
                "VALUES (?, ?, ?, NOW(6), NOW(6))",
            uuidToBytes(userId),
            "device_${userId.toString().take(8)}",
            "fcm_${userId.toString().take(8)}",
        )
    }

    private fun insertWish(userId: UUID): Long {
        jdbcTemplate.update(
            "INSERT INTO wishes (user_id, item_id, created_at, updated_at) VALUES (?, 1, NOW(6), NOW(6))",
            uuidToBytes(userId),
        )
        return jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long::class.java)!!
    }

    private fun insertItemSnapshot(itemId: Long): Long {
        jdbcTemplate.update(
            "INSERT INTO item_snapshots (item_id, created_by, created_at, updated_at) VALUES (?, ?, NOW(6), NOW(6))",
            itemId,
            uuidToBytes(UUID.randomUUID()),
        )
        return jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long::class.java)!!
    }

    private fun insertRelation(
        table: String,
        counterpartColumn: String,
        from: UUID,
        to: UUID,
    ) {
        jdbcTemplate.update(
            "INSERT INTO $table (user_id, $counterpartColumn, created_at, updated_at) VALUES (?, ?, NOW(6), NOW(6))",
            uuidToBytes(from),
            uuidToBytes(to),
        )
    }

    private fun countRelations(
        table: String,
        counterpartColumn: String,
        userId: UUID,
    ): Int =
        jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM $table WHERE user_id = ? OR $counterpartColumn = ?",
            Int::class.java,
            uuidToBytes(userId),
            uuidToBytes(userId),
        )!!

    private fun insertNotification(userId: UUID): Long {
        jdbcTemplate.update(
            "INSERT INTO notifications (user_id, type, title, body, ref_id, is_read, created_at, updated_at) " +
                "VALUES (?, ?, ?, ?, ?, FALSE, NOW(6), NOW(6))",
            uuidToBytes(userId),
            "TOURNAMENT_JOINED",
            "제목",
            "본문",
            1L,
        )
        return jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long::class.java)!!
    }

    @Test
    fun `DELETE users me - MEMBER 가 탈퇴하면 200 과 data null 이 반환된다`() {
        val userId = UUID.randomUUID()
        insertUser(userId, "멤버닉네임", IdentityType.MEMBER)

        mockMvc()
            .perform(
                delete("/api/v1/users/me")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer ${token(userId, IdentityType.MEMBER)}"),
            ).andExpect(status().isOk)
            .andExpect(jsonPath("$.data").value(null))
            .andExpect(jsonPath("$.detail").value("완료했어요."))
    }

    @Test
    fun `DELETE users me - 탈퇴 후 같은 access token 으로 접근하면 401 이 반환된다`() {
        val userId = UUID.randomUUID()
        insertUser(userId, "멤버닉네임", IdentityType.MEMBER)
        val accessToken = token(userId, IdentityType.MEMBER)

        // 탈퇴 — access token denylist 에 마킹된다.
        mockMvc()
            .perform(
                delete("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken"),
            ).andExpect(status().isOk)

        // 탈퇴 직후, 아직 만료 안 된 같은 access token 으로 인증 엔드포인트 호출 → denylist 로 거부(401).
        mockMvc()
            .perform(
                get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken"),
            ).andExpect(status().isUnauthorized)
    }

    @Test
    fun `DELETE users me - 인증 헤더 없으면 401 이 반환된다`() {
        mockMvc()
            .perform(delete("/api/v1/users/me"))
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `DELETE users me - 게스트가 호출하면 403 이 반환된다`() {
        val userId = UUID.randomUUID()
        insertUser(userId, "게스트닉네임", IdentityType.GUEST)

        mockMvc()
            .perform(
                delete("/api/v1/users/me")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer ${token(userId, IdentityType.GUEST)}"),
            ).andExpect(status().isForbidden)
            .andExpect(jsonPath("$.detail").value("게스트는 탈퇴할 수 없어요."))
            .andExpect(jsonPath("$.data").value(null))
    }

    @Test
    fun `DELETE users me - cascade 로 PII 와 콘텐츠가 즉시 하드삭제되고 닉네임이 익명화된다`() {
        val userId = UUID.randomUUID()
        insertUser(userId, "멤버닉네임", IdentityType.MEMBER)
        insertUserDetail(userId)
        insertUserDevice(userId)
        val wishId = insertWish(userId)
        jdbcTemplate.update(
            "INSERT INTO wish_memos (wish_id, content, written_at, created_at, updated_at) VALUES (?, '메모', NOW(6), NOW(6), NOW(6))",
            wishId,
        )
        jdbcTemplate.update(
            "INSERT INTO folders (user_id, name, created_at, updated_at) VALUES (?, '가방', NOW(6), NOW(6))",
            uuidToBytes(userId),
        )
        val folderId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long::class.java)!!
        jdbcTemplate.update(
            "INSERT INTO folder_wishes (folder_id, wish_id, created_at, updated_at) VALUES (?, ?, NOW(6), NOW(6))",
            folderId,
            wishId,
        )
        // 삭제 조건이 빠지면 남의 폴더까지 지워진다. 남아야 하는 행이 있어야 그 회귀를 잡는다
        val otherUserId = UUID.randomUUID()
        insertUser(otherUserId, "다른닉네임", IdentityType.MEMBER)
        val otherWishId = insertWish(otherUserId)
        jdbcTemplate.update(
            "INSERT INTO folders (user_id, name, created_at, updated_at) VALUES (?, '선물', NOW(6), NOW(6))",
            uuidToBytes(otherUserId),
        )
        val otherFolderId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long::class.java)!!
        jdbcTemplate.update(
            "INSERT INTO folder_wishes (folder_id, wish_id, created_at, updated_at) VALUES (?, ?, NOW(6), NOW(6))",
            otherFolderId,
            otherWishId,
        )
        val notificationId = insertNotification(userId)

        mockMvc()
            .perform(
                delete("/api/v1/users/me")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer ${token(userId, IdentityType.MEMBER)}"),
            ).andExpect(status().isOk)

        // cascade(엔티티 remove + tombstone UPDATE)는 테스트 트랜잭션 세션에 버퍼만 된 상태다.
        // jdbcTemplate raw SELECT 는 세션을 경유하지 않으므로, flush 로 DB 에 먼저 내린다.
        entityManager.flush()
        entityManager.clear()

        // user_details 하드삭제
        val detailCount =
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_details WHERE user_id = ?",
                Long::class.java,
                uuidToBytes(userId),
            )
        assertEquals(0L, detailCount)

        // user_devices 하드삭제
        val deviceCount =
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_devices WHERE user_id = ?",
                Long::class.java,
                uuidToBytes(userId),
            )
        assertEquals(0L, deviceCount)

        // wishes 하드삭제 (행 자체가 사라짐)
        val wishCount =
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM wishes WHERE id = ?",
                Long::class.java,
                wishId,
            )
        assertEquals(0L, wishCount, "wish 가 하드삭제되어야 한다")
        val memoCount =
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM wish_memos WHERE wish_id = ?",
                Long::class.java,
                wishId,
            )
        assertEquals(0L, memoCount, "위시 메모가 하드삭제되어야 한다")

        // 폴더와 연결 하드삭제
        val folderCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM folders WHERE id = ?", Long::class.java, folderId)
        assertEquals(0L, folderCount, "폴더가 하드삭제되어야 한다")
        val folderWishCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM folder_wishes WHERE folder_id = ?", Long::class.java, folderId)
        assertEquals(0L, folderWishCount, "폴더 연결이 하드삭제되어야 한다")
        val otherFolderCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM folders WHERE id = ?", Long::class.java, otherFolderId)
        assertEquals(1L, otherFolderCount, "다른 회원의 폴더는 남아야 한다")
        val otherFolderWishCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM folder_wishes WHERE folder_id = ?", Long::class.java, otherFolderId)
        assertEquals(1L, otherFolderWishCount, "다른 회원의 폴더 연결은 남아야 한다")

        // notifications 하드삭제
        val notiCount =
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM notifications WHERE id = ?",
                Long::class.java,
                notificationId,
            )
        assertEquals(0L, notiCount, "notification 이 하드삭제되어야 한다")

        // users tombstone — 행은 남고 닉네임이 익명화됨
        val nickname =
            jdbcTemplate.queryForObject(
                "SELECT nickname FROM users WHERE id = ?",
                String::class.java,
                uuidToBytes(userId),
            )
        assertNotEquals("멤버닉네임", nickname)
        assertEquals("탈퇴" + userId.toString().replace("-", "").take(8), nickname)
        val userDeletedAt =
            jdbcTemplate.queryForObject(
                "SELECT deleted_at FROM users WHERE id = ?",
                java.sql.Timestamp::class.java,
                uuidToBytes(userId),
            )
        assertNotNull(userDeletedAt, "user 가 tombstone 으로 soft-delete 되어야 한다")
    }

    @Test
    fun `DELETE users me - 친구와 차단은 어느 쪽이 만들었든 지워지고 남들끼리의 관계는 남는다`() {
        val me = UUID.randomUUID()
        val other = UUID.randomUUID()
        val third = UUID.randomUUID()
        insertUser(me, "나", IdentityType.MEMBER)
        insertUser(other, "상대", IdentityType.MEMBER)
        insertUser(third, "제삼자", IdentityType.MEMBER)
        listOf(me to other, other to me, other to third).forEach { (from, to) ->
            insertRelation("friendships", "friend_id", from, to)
            insertRelation("user_blocks", "blocked_id", from, to)
        }

        mockMvc()
            .perform(
                delete("/api/v1/users/me")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer ${token(me, IdentityType.MEMBER)}"),
            ).andExpect(status().isOk)
        entityManager.flush()

        listOf("friendships" to "friend_id", "user_blocks" to "blocked_id").forEach { (table, counterpart) ->
            assertEquals(0, countRelations(table, counterpart, me), "$table 에 탈퇴자의 행이 남았다")
            assertEquals(1, countRelations(table, counterpart, third), "$table 에서 남들끼리의 행이 지워졌다")
        }
    }

    @Test
    fun `DELETE users me - access token 을 막은 뒤에 SSE 연결을 끊는다`() {
        val userId = UUID.randomUUID()
        insertUser(userId, "멤버닉네임", IdentityType.MEMBER)
        localSseDelivery.open(userId)
        // 먼저 끊으면 아직 유효한 토큰으로 다시 붙을 수 있다
        var connectionsWhenBlocked = 0
        stubWithdrawnTokenStore.behavior = { id ->
            connectionsWhenBlocked = sseEmitterRegistry.connectionsOf(id).size
            stubWithdrawnTokenStore.defaultBehavior(id)
        }

        try {
            mockMvc()
                .perform(
                    delete("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer ${token(userId, IdentityType.MEMBER)}"),
                ).andExpect(status().isOk)
        } finally {
            stubWithdrawnTokenStore.reset()
        }

        assertEquals(1, connectionsWhenBlocked)
        assertTrue(sseEmitterRegistry.connectionsOf(userId).isEmpty())
    }

    @Test
    fun `탈퇴 정리는 토큰 무효화와 SSE 종료가 이 순서로 가장 먼저 돈다`() {
        // 빈 등록 순서가 우연히 맞아도 통과하지 않게 뒤집은 뒤 정렬한다
        val ordered = withdrawalCleanupPorts.reversed().sortedWith(AnnotationAwareOrderComparator.INSTANCE)

        assertEquals(listOf(WithdrawnTokenCleanupAdapter::class, WithdrawnSseCleanupAdapter::class), ordered.take(2).map { it::class })
    }

    @Test
    fun `DELETE users me - 정리 하나가 실패해도 200 이고 나머지 정리는 진행된다`() {
        val userId = UUID.randomUUID()
        insertUser(userId, "멤버닉네임", IdentityType.MEMBER)
        localSseDelivery.open(userId)
        stubImageStorage.deleteByPrefixBehavior = { prefix ->
            if (prefix.startsWith(GiveawayCaptureKey.PREFIX)) throw RuntimeException("s3 down")
        }

        try {
            mockMvc()
                .perform(
                    delete("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer ${token(userId, IdentityType.MEMBER)}"),
                ).andExpect(status().isOk)
        } finally {
            stubImageStorage.deleteByPrefixBehavior = stubImageStorage.defaultDeleteByPrefixBehavior
        }

        assertTrue(sseEmitterRegistry.connectionsOf(userId).isEmpty())
        assertContains(stubImageStorage.deletedPrefixes, "profiles/$userId/")
    }

    // 탈퇴해도 공유 토너먼트 히스토리엔 참여자로 남으므로, 프사는 빈 값이 아니라 탈퇴 전용 기본 아바타여야 한다.
    // 단언 기준을 DefaultProfileImages.deleted() 로 두어(하드코딩 URL 이 아니라) env 별 publicBaseUrl 조립까지 함께 고정한다.
    @Test
    fun `DELETE users me - 탈퇴하면 프로필이 탈퇴 전용 기본 아바타로 덮인다`() {
        val userId = UUID.randomUUID()
        insertUser(userId, "멤버닉네임", IdentityType.MEMBER)

        mockMvc()
            .perform(
                delete("/api/v1/users/me")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer ${token(userId, IdentityType.MEMBER)}"),
            ).andExpect(status().isOk)

        // tombstone UPDATE 는 테스트 트랜잭션 세션에 버퍼만 된 상태다. raw SELECT 는 세션을 경유하지 않으므로 먼저 flush 한다.
        entityManager.flush()
        entityManager.clear()

        val profileImage =
            jdbcTemplate.queryForObject(
                "SELECT profile_image FROM users WHERE id = ?",
                String::class.java,
                uuidToBytes(userId),
            )
        assertEquals(defaultProfileImages.deleted(), profileImage)
        assertTrue(profileImage!!.endsWith("/defaults/user-deleted.png"), "탈퇴 아바타 키가 아니다: $profileImage")
    }

    @Test
    fun `DELETE users me - 공유 토너먼트 출전 아이템은 보존된다`() {
        val userId = UUID.randomUUID()
        insertUser(userId, "멤버닉네임", IdentityType.MEMBER)
        // 이 유저가 출전시킨 tournament_item 1건 (공유 토너먼트 자산). 출전 시점 고정 snapshot 을 먼저 만들고 그 id 를 snapshot_id 로 넣는다.
        val snapshotId = insertItemSnapshot(itemId = 1L)
        jdbcTemplate.update(
            "INSERT INTO tournament_items (tournament_id, snapshot_id, user_id, created_at, updated_at) " +
                "VALUES (?, ?, ?, NOW(6), NOW(6))",
            999L,
            snapshotId,
            uuidToBytes(userId),
        )

        mockMvc()
            .perform(
                delete("/api/v1/users/me")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer ${token(userId, IdentityType.MEMBER)}"),
            ).andExpect(status().isOk)

        // tournament_items 는 절대 건드리지 않는다 — 행이 그대로 남아야 한다(userId 는 tombstone 으로 "탈퇴회원" 으로 풀림).
        val tiCount =
            jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tournament_items WHERE user_id = ? AND deleted_at IS NULL",
                Long::class.java,
                uuidToBytes(userId),
            )
        assertEquals(1L, tiCount)
    }

    @Test
    fun `DELETE users me - 탈퇴 시 S3 프로필 prefix 가 삭제 호출된다`() {
        val userId = UUID.randomUUID()
        insertUser(userId, "멤버닉네임", IdentityType.MEMBER)

        mockMvc()
            .perform(
                delete("/api/v1/users/me")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer ${token(userId, IdentityType.MEMBER)}"),
            ).andExpect(status().isOk)

        // 탈퇴 시 유저 프로필 이미지(얼굴 등 PII)를 S3 에서 prefix 통째로 파기한다.
        assertContains(stubImageStorage.deletedPrefixes, "profiles/$userId/")
    }

    @Test
    fun `withdraw 를 두 번 호출해도 멱등하게 tombstone 이 유지된다`() {
        // HTTP 로는 첫 탈퇴 후 그 토큰이 denylist 로 막혀(401) 두 번째 호출이 서비스까지 못 닿으므로,
        // 서비스 멱등성(이미 tombstone 이어도 안전)은 withdrawalService 를 직접 두 번 호출해 검증한다.
        val userId = UUID.randomUUID()
        insertUser(userId, "멤버닉네임", IdentityType.MEMBER)

        withdrawalService.withdraw(userId)
        withdrawalService.withdraw(userId) // 두 번째도 예외 없이 멱등 통과

        // tombstone UPDATE 가 세션에 버퍼만 된 상태이므로 jdbcTemplate 검증 전 flush 한다.
        entityManager.flush()
        entityManager.clear()

        val nickname =
            jdbcTemplate.queryForObject(
                "SELECT nickname FROM users WHERE id = ?",
                String::class.java,
                uuidToBytes(userId),
            )
        assertEquals("탈퇴" + userId.toString().replace("-", "").take(8), nickname)
    }

    @Test
    fun `markWithdrawn 이 실패해도 탈퇴는 200 으로 완료되고 실패 메트릭이 오른다`() {
        val userId = UUID.randomUUID()
        insertUser(userId, "멤버닉네임", IdentityType.MEMBER)
        // Redis 장애로 access denylist 마킹이 던지는 상황.
        stubWithdrawnTokenStore.behavior = { throw RuntimeException("redis down") }
        val before =
            meterRegistry
                .counter(
                    com.depromeet.piki.auth.service.WithdrawalMetrics.METRIC,
                    com.depromeet.piki.auth.service.WithdrawalMetrics.TAG_STEP,
                    com.depromeet.piki.auth.service.WithdrawalMetrics.STEP_MARK_WITHDRAWN,
                ).count()

        try {
            mockMvc()
                .perform(
                    delete("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer ${token(userId, IdentityType.MEMBER)}"),
                ).andExpect(status().isOk)
                .andExpect(jsonPath("$.detail").value("완료했어요."))
        } finally {
            stubWithdrawnTokenStore.reset()
        }

        // DB 는 정상 탈퇴(tombstone)돼야 한다 — 무효화 실패가 탈퇴를 되돌리지 않는다.
        entityManager.flush()
        entityManager.clear()
        val deletedAt =
            jdbcTemplate.queryForObject(
                "SELECT deleted_at FROM users WHERE id = ?",
                java.sql.Timestamp::class.java,
                uuidToBytes(userId),
            )
        assertNotNull(deletedAt)
        // 최종 실패가 메트릭으로 관측돼야 한다.
        val after =
            meterRegistry
                .counter(
                    com.depromeet.piki.auth.service.WithdrawalMetrics.METRIC,
                    com.depromeet.piki.auth.service.WithdrawalMetrics.TAG_STEP,
                    com.depromeet.piki.auth.service.WithdrawalMetrics.STEP_MARK_WITHDRAWN,
                ).count()
        assertEquals(before + 1.0, after)
    }

    @Test
    fun `refresh 토큰 삭제가 실패해도 탈퇴는 200 이고 markWithdrawn 은 정상 실행된다`() {
        val userId = UUID.randomUUID()
        insertUser(userId, "멤버닉네임", IdentityType.MEMBER)
        // refresh 삭제만 던지고, 이후 단계(markWithdrawn)는 정상이어야 한다 — best-effort 격리.
        stubRefreshTokenStore.onDeleteAll = { throw RuntimeException("redis down") }
        val before =
            meterRegistry
                .counter(
                    com.depromeet.piki.auth.service.WithdrawalMetrics.METRIC,
                    com.depromeet.piki.auth.service.WithdrawalMetrics.TAG_STEP,
                    com.depromeet.piki.auth.service.WithdrawalMetrics.STEP_REFRESH,
                ).count()

        try {
            mockMvc()
                .perform(
                    delete("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer ${token(userId, IdentityType.MEMBER)}"),
                ).andExpect(status().isOk)
        } finally {
            stubRefreshTokenStore.reset()
        }

        // refresh 실패가 markWithdrawn 을 막지 않았어야 한다 — denylist 에 마킹돼 있다.
        assertTrue(stubWithdrawnTokenStore.isWithdrawn(userId))
        // refresh 실패도 STEP_REFRESH 메트릭으로 관측돼야 한다 — record 호출이 지워지거나
        // 잘못된 step 을 넘기면 이 단언이 잡는다.
        val after =
            meterRegistry
                .counter(
                    com.depromeet.piki.auth.service.WithdrawalMetrics.METRIC,
                    com.depromeet.piki.auth.service.WithdrawalMetrics.TAG_STEP,
                    com.depromeet.piki.auth.service.WithdrawalMetrics.STEP_REFRESH,
                ).count()
        assertEquals(before + 1.0, after)
    }

    @Test
    fun `markWithdrawn 이 1회 실패해도 즉시 재시도로 성공하면 메트릭이 오르지 않는다`() {
        val userId = UUID.randomUUID()
        insertUser(userId, "멤버닉네임", IdentityType.MEMBER)
        // 1회째만 던지고 2회째는 실제 저장(순간 blip 재현).
        var calls = 0
        stubWithdrawnTokenStore.behavior = { id ->
            calls++
            if (calls == 1) throw RuntimeException("redis blip") else stubWithdrawnTokenStore.defaultBehavior(id)
        }
        val before =
            meterRegistry
                .counter(
                    com.depromeet.piki.auth.service.WithdrawalMetrics.METRIC,
                    com.depromeet.piki.auth.service.WithdrawalMetrics.TAG_STEP,
                    com.depromeet.piki.auth.service.WithdrawalMetrics.STEP_MARK_WITHDRAWN,
                ).count()

        try {
            mockMvc()
                .perform(
                    delete("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer ${token(userId, IdentityType.MEMBER)}"),
                ).andExpect(status().isOk)

            // 2회 호출(최초 + 재시도 1회)로 끝나야 한다. reset() 이 markWithdrawnInvocations 도 비우므로 finally 전에 단언한다.
            assertEquals(2, stubWithdrawnTokenStore.markWithdrawnInvocations.count { it == userId })
            // 재시도가 성공했으니 denylist 에 마킹돼 있고, 실패 메트릭은 오르지 않았어야 한다.
            assertTrue(stubWithdrawnTokenStore.isWithdrawn(userId))
        } finally {
            stubWithdrawnTokenStore.reset()
        }

        val after =
            meterRegistry
                .counter(
                    com.depromeet.piki.auth.service.WithdrawalMetrics.METRIC,
                    com.depromeet.piki.auth.service.WithdrawalMetrics.TAG_STEP,
                    com.depromeet.piki.auth.service.WithdrawalMetrics.STEP_MARK_WITHDRAWN,
                ).count()
        assertEquals(before, after)
    }
}
