package com.depromeet.piki.giveaway.controller

import com.depromeet.piki.auth.infrastructure.jwt.JwtProvider
import com.depromeet.piki.giveaway.domain.GiveawayCaptureKey
import com.depromeet.piki.support.IntegrationTestSupport
import com.depromeet.piki.support.StubImageStorage
import com.depromeet.piki.support.uuidToBytes
import com.depromeet.piki.user.domain.IdentityType
import org.hamcrest.Matchers.startsWith
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.context.WebApplicationContext
import tools.jackson.databind.ObjectMapper
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// 마감 이후 거부는 HTTP 로 재현하지 않는다. 수명 짧은 이벤트 기능이라 경계값은 GiveawayPeriodTest 가 본다
@Transactional
class GiveawayIntegrationTest : IntegrationTestSupport() {
    @Autowired private lateinit var webApplicationContext: WebApplicationContext

    @Autowired private lateinit var jdbcTemplate: JdbcTemplate

    @Autowired private lateinit var jwtProvider: JwtProvider

    @Autowired private lateinit var stubImageStorage: StubImageStorage

    @Autowired private lateinit var objectMapper: ObjectMapper

    @Test
    fun `회원이 캡처를 올리고 응모하면 201 이고 내 응모 상태가 바뀐다`() {
        val mockMvc = mockMvc()
        val me = member()
        mockMvc
            .perform(get(ME).by(me))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.data.entered").value(false))
            .andExpect(jsonPath("$.data.closed").value(false))
            .andExpect(jsonPath("$.data.closesAt").value("2999-01-01T00:00:00+09:00"))

        val key = presign(mockMvc, me)
        mockMvc
            .perform(post(ENTRIES).by(me).json(entryBody(key, instagramId = "@Yebin.Day")))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.code").doesNotExist())
            .andExpect(jsonPath("$.data.instagramId").value("yebin.day"))
            .andExpect(jsonPath("$.data.email").value("yebin@piki.day"))

        mockMvc.perform(get(ME).by(me)).andExpect(jsonPath("$.data.entered").value(true))
    }

    @Test
    fun `게스트는 캡처 업로드 URL 을 받지 못하고 GIVEAWAY-001 로 403 이 반환된다`() {
        val guest = UUID.randomUUID().also { insertUser(it, IdentityType.GUEST) }

        mockMvc()
            .perform(post(CAPTURE_UPLOAD).by(guest, IdentityType.GUEST).json(PRESIGN_BODY))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("GIVEAWAY-001"))
    }

    @Test
    fun `이미 응모한 회원이 다시 응모하면 GIVEAWAY-002 로 409 가 반환된다`() {
        val mockMvc = mockMvc()
        val me = member()
        mockMvc.perform(post(ENTRIES).by(me).json(entryBody(presign(mockMvc, me)))).andExpect(status().isCreated)

        mockMvc
            .perform(post(ENTRIES).by(me).json(entryBody(GiveawayCaptureKey.newFor(me, "jpg").value)))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.code").value("GIVEAWAY-002"))
    }

    @Test
    fun `업로드를 마치지 않은 캡처로 응모하면 UPLOAD-002 로 400 이 반환된다`() {
        val mockMvc = mockMvc()
        val me = member()
        val key = presign(mockMvc, me)
        stubImageStorage.existsBehavior = { false }

        try {
            mockMvc
                .perform(post(ENTRIES).by(me).json(entryBody(key)))
                .andExpect(status().isBadRequest)
                .andExpect(jsonPath("$.code").value("UPLOAD-002"))
        } finally {
            stubImageStorage.existsBehavior = stubImageStorage.defaultExistsBehavior
        }
    }

    @Test
    fun `탈퇴하면 응모 행과 캡처가 함께 지워진다`() {
        val mockMvc = mockMvc()
        val me = member()
        mockMvc.perform(post(ENTRIES).by(me).json(entryBody(presign(mockMvc, me)))).andExpect(status().isCreated)

        mockMvc.perform(delete("/api/v1/users/me").by(me)).andExpect(status().isOk)

        val remaining =
            jdbcTemplate.queryForObject("SELECT COUNT(*) FROM giveaway_entries WHERE user_id = ?", Long::class.java, uuidToBytes(me))
        assertEquals(0L, remaining)
        assertTrue(GiveawayCaptureKey.prefixOf(me) in stubImageStorage.deletedPrefixes)
    }

    private fun presign(
        mockMvc: MockMvc,
        userId: UUID,
    ): String {
        val body =
            mockMvc
                .perform(post(CAPTURE_UPLOAD).by(userId).json(PRESIGN_BODY))
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.data.uploadUrl").value(startsWith(StubImageStorage.BASE_URL)))
                .andReturn()
                .response
                .contentAsString
        return objectMapper.readTree(body).at("/data/imageKey").asText()
    }

    private fun entryBody(
        captureImageKey: String,
        instagramId: String = "yebin.day",
    ): String =
        """{"instagramId":"$instagramId","email":"yebin@piki.day","captureImageKey":"$captureImageKey",""" +
            """"privacyAgreed":true,"marketingAgreed":false}"""

    private fun mockMvc(): MockMvc =
        MockMvcBuilders
            .webAppContextSetup(webApplicationContext)
            .apply<DefaultMockMvcBuilder>(springSecurity())
            .build()

    private fun insertUser(
        userId: UUID,
        identityType: IdentityType,
    ) {
        jdbcTemplate.update(
            "INSERT INTO users (id, nickname, identity_type, created_at, updated_at) VALUES (?, ?, ?, NOW(6), NOW(6))",
            uuidToBytes(userId),
            userId.toString().take(10),
            identityType.name,
        )
    }

    private fun member(): UUID = UUID.randomUUID().also { insertUser(it, IdentityType.MEMBER) }

    private fun MockHttpServletRequestBuilder.by(
        userId: UUID,
        identityType: IdentityType = IdentityType.MEMBER,
    ): MockHttpServletRequestBuilder =
        header(HttpHeaders.AUTHORIZATION, "Bearer ${jwtProvider.generateAccessToken(userId, identityType)}")

    private fun MockHttpServletRequestBuilder.json(body: String): MockHttpServletRequestBuilder =
        contentType(MediaType.APPLICATION_JSON).content(body)

    companion object {
        private const val ENTRIES = "/api/v1/giveaways/entries"
        private const val CAPTURE_UPLOAD = "$ENTRIES/capture-upload"
        private const val ME = "$ENTRIES/me"
        private const val PRESIGN_BODY = """{"contentType":"image/jpeg","contentLength":8388608}"""
    }
}
