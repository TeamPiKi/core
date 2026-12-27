package com.depromeet.piki.admin.extraction

import com.depromeet.piki.admin.audit.AdminAuditAction
import com.depromeet.piki.admin.audit.AdminAuditLogJpaRepository
import com.depromeet.piki.contracts.extraction.v1.ExtractionRule
import com.depromeet.piki.product.rule.CommonRuleDomainJpaRepository
import com.depromeet.piki.product.rule.ExtractionRuleEntity
import com.depromeet.piki.product.rule.ExtractionRuleJpaRepository
import com.depromeet.piki.product.service.remote.ExtractionRuleProbeResult
import com.depromeet.piki.product.service.remote.ExtractionRuleReading
import com.depromeet.piki.support.IntegrationTestSupport
import com.depromeet.piki.support.StubExtractionRuleProbe
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.context.WebApplicationContext
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// "공통 규칙으로 처리" 등록의 contract (#1354). 공통 규칙이 읽은 값을 운영자가 본 뒤에만 저장된다.
@Transactional
class AdminCommonRuleDomainIntegrationTest : IntegrationTestSupport() {
    @Autowired
    private lateinit var webApplicationContext: WebApplicationContext

    @Autowired
    private lateinit var repository: CommonRuleDomainJpaRepository

    @Autowired
    private lateinit var ruleRepository: ExtractionRuleJpaRepository

    @Autowired
    private lateinit var auditLogRepository: AdminAuditLogJpaRepository

    @Autowired
    private lateinit var probe: StubExtractionRuleProbe

    private val sampleUrl = "https://www.musinsa.com/products/4321"
    private val path = "/admin/extraction-rules/common-domains"

    private fun mockMvc(): MockMvc =
        MockMvcBuilders
            .webAppContextSetup(webApplicationContext)
            .apply<DefaultMockMvcBuilder>(springSecurity())
            .build()

    private fun read(
        currentPrice: Int? = 39_000,
        originalPrice: Int? = 59_000,
        matched: Boolean = true,
    ) = ExtractionRuleProbeResult(
        matched = matched,
        byRule = ExtractionRuleReading(name = null, imageUrl = null, currentPrice = null, originalPrice = null),
        byCommon = ExtractionRuleReading(name = "릴렉스 핏 후디", imageUrl = null, currentPrice = currentPrice, originalPrice = originalPrice),
        ruleError = null,
        finalUrl = sampleUrl,
        unreadFields = emptyList(),
        discarded = false,
        noDiscountApplied = false,
    )

    private fun form(memo: String = ""): MockHttpServletRequestBuilder =
        post(path).with(csrf()).param("domain", " Musinsa.com ").param("sampleUrl", sampleUrl).param("memo", memo)

    private fun confirmationShown(mockMvc: MockMvc): String {
        val html =
            mockMvc
                .perform(form())
                .andExpect(status().isOk)
                .andReturn()
                .response.contentAsString
        return Regex("name=\"confirmation\" value=\"([0-9a-f]+)\"").find(html)!!.groupValues[1]
    }

    private fun register(
        mockMvc: MockMvc,
        memo: String = "",
    ) {
        mockMvc
            .perform(form(memo).param("confirmation", confirmationShown(mockMvc)))
            .andExpect(redirectedUrl("/admin/extraction-rules?commonSaved#common"))
    }

    @Test
    fun `읽힌 값을 본 적 없으면 저장하지 않고 값부터 보여 주며 확인을 실어 다시 누르면 저장된다`() {
        val mockMvc = mockMvc()
        probe.behavior = { _, _ -> read() }

        mockMvc
            .perform(form())
            .andExpect(status().isOk)
            .andExpect(content().string(containsString("릴렉스 핏 후디")))
            .andExpect(content().string(containsString("39,000")))
            .andExpect(content().string(containsString("59,000")))
        assertEquals(0, repository.count())

        register(mockMvc, memo = "12월 조사")

        val saved = repository.findAll().single()
        assertEquals("musinsa.com", saved.domain)
        assertEquals(39_000, saved.currentPrice)
        assertEquals(59_000, saved.originalPrice)
        assertEquals("12월 조사", saved.memo)
        val probedRule = probe.calls.last().second
        assertEquals("musinsa.com", probedRule.host)
        assertEquals(ExtractionRule.newBuilder().setHost("musinsa.com").build(), probedRule)
        assertTrue(
            auditLogRepository.findAll().any {
                it.action == AdminAuditAction.EXTRACTION_RULE_UPDATE.name && it.detail.contains("musinsa.com 등록 판매가 39000 정가 59000")
            },
        )
        mockMvc
            .perform(get("/admin/extraction-rules"))
            .andExpect(content().string(containsString("musinsa.com")))
            .andExpect(content().string(containsString("12월 조사")))
    }

    @Test
    fun `화면에서 본 값과 지금 읽힌 값이 다르면 저장하지 않고 새 값을 보여 준다`() {
        val mockMvc = mockMvc()
        probe.behavior = { _, _ -> read() }
        val seen = confirmationShown(mockMvc)

        probe.behavior = { _, _ -> read(currentPrice = 45_000) }
        mockMvc
            .perform(form().param("confirmation", seen))
            .andExpect(status().isOk)
            .andExpect(content().string(containsString("45,000")))

        assertEquals(0, repository.count())
    }

    @Test
    fun `공통 규칙이 판매가를 읽지 못한 도메인은 등록되지 않는다`() {
        probe.behavior = { _, _ -> read(currentPrice = null) }

        mockMvc()
            .perform(form())
            .andExpect(status().isOk)
            .andExpect(content().string(containsString(AdminCommonRuleDomainService.MESSAGE_NOT_READ)))

        assertEquals(0, repository.count())
    }

    @Test
    fun `상품 주소가 그 도메인의 것이 아니면 등록되지 않는다`() {
        probe.behavior = { _, _ -> read(matched = false) }

        mockMvc()
            .perform(form())
            .andExpect(status().isOk)
            .andExpect(content().string(containsString("musinsa.com 의 것이 아닙니다")))

        assertEquals(0, repository.count())
    }

    @Test
    fun `켜진 몰별 규칙이 있는 도메인과 그 서브도메인은 등록되지 않는다`() {
        ruleRepository.save(
            ExtractionRuleEntity("무신사", """{"host":"musinsa.com","absentOriginalPrice":"NO_DISCOUNT"}""", sampleUrl, enabled = true),
        )
        probe.behavior = { _, _ -> read() }

        val mockMvc = mockMvc()
        mockMvc
            .perform(form())
            .andExpect(status().isOk)
            .andExpect(content().string(containsString(AdminCommonRuleDomainService.MESSAGE_HAS_RULE)))
        mockMvc
            .perform(post(path).with(csrf()).param("domain", "store.musinsa.com").param("sampleUrl", sampleUrl))
            .andExpect(status().isOk)
            .andExpect(content().string(containsString(AdminCommonRuleDomainService.MESSAGE_HAS_RULE)))

        assertEquals(0, repository.count())
    }

    @Test
    fun `정가가 읽히지 않은 상품도 등록되고 같은 도메인을 다시 등록하면 그날 읽은 값으로 바뀐다`() {
        val mockMvc = mockMvc()
        probe.behavior = { _, _ -> read(originalPrice = null) }
        register(mockMvc)
        assertNull(repository.findAll().single().originalPrice)

        probe.behavior = { _, _ -> read(currentPrice = 35_000, originalPrice = 59_000) }
        mockMvc
            .perform(form())
            .andExpect(content().string(containsString("지난 확인")))
            .andExpect(content().string(containsString("39,000")))
            .andExpect(content().string(containsString("35,000")))
        register(mockMvc)

        val saved = repository.findAll().single()
        assertEquals(35_000, saved.currentPrice)
        assertEquals(59_000, saved.originalPrice)
        assertTrue(auditLogRepository.findAll().any { it.detail.contains("musinsa.com 다시 확인 판매가 35000 정가 59000 (이전 판매가 39000 정가 없음)") })
    }

    @Test
    fun `삭제하면 목록에서 빠진다`() {
        val mockMvc = mockMvc()
        probe.behavior = { _, _ -> read() }
        register(mockMvc)
        val id = repository.findAll().single().getId()

        mockMvc
            .perform(post("$path/$id/delete").with(csrf()))
            .andExpect(redirectedUrl("/admin/extraction-rules?commonDeleted#common"))

        assertEquals(0, repository.count())
    }
}
