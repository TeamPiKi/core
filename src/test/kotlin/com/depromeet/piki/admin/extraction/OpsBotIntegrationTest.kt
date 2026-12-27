package com.depromeet.piki.admin.extraction

import com.depromeet.piki.admin.access.OpsBotAccessFilter
import com.depromeet.piki.admin.audit.AdminAuditLogJpaRepository
import com.depromeet.piki.contracts.extraction.v1.ExtractionRule
import com.depromeet.piki.contracts.extraction.v1.FieldSource
import com.depromeet.piki.product.rule.ExtractionRuleJpaRepository
import com.depromeet.piki.product.rule.ExtractionRulePublisher
import com.depromeet.piki.product.rule.ExtractionRuleRevisionJpaRepository
import com.depromeet.piki.product.rule.ExtractionRuleStore
import com.depromeet.piki.product.rule.SaveExtractionRuleCommand
import com.depromeet.piki.product.service.remote.ExtractionRuleProbeResult
import com.depromeet.piki.product.service.remote.ExtractionRuleReading
import com.depromeet.piki.support.IntegrationTestSupport
import com.depromeet.piki.support.StubExtractionRuleProbe
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.data.redis.core.StringRedisTemplate
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// 자동 롤백을 쓰지 않는 이유는 AdminExtractionRuleIntegrationTest 와 같다
class OpsBotIntegrationTest : IntegrationTestSupport() {
    @Autowired
    private lateinit var webApplicationContext: WebApplicationContext

    @Autowired
    private lateinit var accessFilter: OpsBotAccessFilter

    @Autowired
    private lateinit var store: ExtractionRuleStore

    @Autowired
    private lateinit var ruleRepository: ExtractionRuleJpaRepository

    @Autowired
    private lateinit var revisionRepository: ExtractionRuleRevisionJpaRepository

    @Autowired
    private lateinit var auditLogRepository: AdminAuditLogJpaRepository

    @Autowired
    private lateinit var redisTemplate: StringRedisTemplate

    @Autowired
    private lateinit var probe: StubExtractionRuleProbe

    @Autowired
    private lateinit var jdbcTemplate: JdbcTemplate

    private val sampleUrl = "https://zigzag.kr/catalog/products/1"
    private val gapUrl = "https://zigzag.kr/catalog/products/2"
    private val existingSource = """{"json":{"script":"#__NEXT_DATA__","pointer":"/a"}}"""
    private val newSource = """{"json":{"script":"#__NEXT_DATA__","pointer":"/b"}}"""

    private fun mockMvc(): MockMvc =
        MockMvcBuilders
            .webAppContextSetup(webApplicationContext)
            .addFilters<DefaultMockMvcBuilder>(accessFilter)
            .apply<DefaultMockMvcBuilder>(springSecurity())
            .build()

    private fun scenario(block: () -> Unit) {
        probe.calls.clear()
        try {
            block()
        } finally {
            revisionRepository.deleteAll()
            ruleRepository.deleteAll()
            auditLogRepository.deleteAll()
            jdbcTemplate.update("DELETE FROM extraction_rule_sources")
            redisTemplate.delete(ExtractionRulePublisher.KEY)
            redisTemplate.keys(OpsBotQuota.KEY_PREFIX + "*").forEach { redisTemplate.delete(it) }
        }
    }

    private fun saved(
        ruleJson: String = """{"host":"zigzag.kr","originalPrice":$existingSource}""",
        enabled: Boolean = true,
    ): Long = store.create(SaveExtractionRuleCommand("지그재그", ruleJson, sampleUrl, enabled, "운영자"))

    private fun propose(
        body: String,
        token: String? = "test-ops-bot-token",
    ): ResultActions {
        val request = post("/admin-access/ops/original-price-sources").contentType(MediaType.APPLICATION_JSON).content(body)
        token?.let { request.header(HttpHeaders.AUTHORIZATION, "Bearer $it") }
        return mockMvc().perform(request)
    }

    private fun appendBody(
        ruleId: Long,
        url: String = gapUrl,
        originalPrice: Int = 129_000,
    ) = """{"ruleId":$ruleId,"source":$newSource,"evidence":[{"url":"$url","originalPrice":$originalPrice}]}"""

    private fun createBody(
        host: String,
        url: String = gapUrl,
    ) = """{"host":"$host","source":$newSource,"evidence":[{"url":"$url","originalPrice":129000}]}"""

    private fun lastOriginalPriceSourceId(rule: ExtractionRule): String {
        val source = rule.originalPrice
        return if (source.sourceCase == FieldSource.SourceCase.FIRST_OF) source.firstOf.sourcesList.last().id else source.id
    }

    private fun read(
        url: String,
        originalPrice: Int?,
        sourceIds: Set<String> = emptySet(),
        matched: Boolean = true,
    ) = ExtractionRuleProbeResult(
        matched = matched,
        byRule = ExtractionRuleReading(name = null, imageUrl = null, currentPrice = null, originalPrice = originalPrice),
        byCommon = ExtractionRuleReading(name = "상품", imageUrl = null, currentPrice = 69_000, originalPrice = null),
        ruleError = null,
        finalUrl = url,
        unreadFields = if (originalPrice is Int) emptyList() else listOf("originalPrice"),
        discarded = false,
        noDiscountApplied = false,
        ruleSourceIds = sourceIds,
    )

    // 근거 주소에서는 새 자리가 읽고, 기존 시험 주소에서는 앞 자리가 읽는다
    private fun newSourceReadsGapPage(gapPrice: Int = 129_000) {
        probe.behavior = { link, rule ->
            if (link.toString() == gapUrl) {
                read(gapUrl, gapPrice, setOf(lastOriginalPriceSourceId(rule)))
            } else {
                read(sampleUrl, 50_000, setOf("앞 자리"))
            }
        }
    }

    private fun originalPriceOf(id: Long): String = ruleRepository.findById(id).get().ruleJson

    @Test
    fun `토큰이 없거나 틀리면 경로가 없는 것처럼 답하고 시험 추출을 하지 않는다`() =
        scenario {
            val id = saved()

            propose(appendBody(id), token = null).andExpect(status().isNotFound)
            propose(appendBody(id), token = "wrong").andExpect(status().isNotFound)

            assertTrue(probe.calls.isEmpty())
        }

    @Test
    fun `새 자리가 근거 주소에서 근거의 정가를 읽으면 규칙의 정가 자리 끝에 붙인다`() =
        scenario {
            val id = saved()
            newSourceReadsGapPage()

            propose(appendBody(id))
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.applied").value(true))
                .andExpect(jsonPath("$.ruleId").value(id))

            val rule = ruleRepository.findById(id).get()
            assertEquals("""{"host":"zigzag.kr","originalPrice":{"firstOf":{"sources":[$existingSource,$newSource]}}}""", rule.ruleJson)
            assertEquals(sampleUrl, rule.sampleUrl)
            assertEquals(OriginalPriceSourceAutoApplyService.ACTOR, revisionRepository.findTop20ByExtractionRuleIdOrderByIdDesc(id).first().actor)
            assertEquals(OriginalPriceSourceAutoApplyService.ACTOR, auditLogRepository.findAll().single().actor)
        }

    @Test
    fun `같은 자리가 이미 있으면 시험 없이 반영된 것으로 답한다`() =
        scenario {
            val id = saved("""{"host":"zigzag.kr","originalPrice":{"firstOf":{"sources":[$existingSource,$newSource]}}}""")

            propose(appendBody(id)).andExpect(jsonPath("$.applied").value(true))

            assertTrue(probe.calls.isEmpty())
            assertEquals(1, revisionRepository.count())
        }

    @Test
    fun `근거 주소에서 앞 자리가 이미 읽으면 붙이지 않는다`() =
        scenario {
            val id = saved()
            probe.behavior = { _, _ -> read(gapUrl, 129_000, setOf("앞 자리")) }

            propose(appendBody(id))
                .andExpect(jsonPath("$.applied").value(false))
                .andExpect(jsonPath("$.reason").value("NEW_SOURCE_NOT_READ"))

            assertEquals("""{"host":"zigzag.kr","originalPrice":$existingSource}""", originalPriceOf(id))
        }

    @Test
    fun `새 자리가 읽은 정가가 근거와 다르거나 판매가보다 크지 않으면 붙이지 않는다`() =
        scenario {
            val id = saved()

            newSourceReadsGapPage(gapPrice = 99_000)
            propose(appendBody(id)).andExpect(jsonPath("$.reason").value("VALUE_MISMATCH"))

            newSourceReadsGapPage(gapPrice = 69_000)
            propose(appendBody(id, originalPrice = 69_000)).andExpect(jsonPath("$.reason").value("NOT_ABOVE_CURRENT_PRICE"))

            assertEquals(1, revisionRepository.count())
        }

    @Test
    fun `기존 시험 주소에서 새 자리가 렌더한 화면의 앞 자리와 다른 정가를 읽으면 붙이지 않는다`() =
        scenario {
            val id = saved()
            probe.behavior = { link, rule ->
                when {
                    link.toString() == gapUrl -> read(gapUrl, 129_000, setOf(lastOriginalPriceSourceId(rule)))
                    rule.fetch == ExtractionRule.FetchMode.RENDER -> read(sampleUrl, 50_000, setOf("앞 자리"))
                    else -> read(sampleUrl, 80_000, setOf(lastOriginalPriceSourceId(rule)))
                }
            }

            propose(appendBody(id)).andExpect(jsonPath("$.reason").value("SAMPLE_CONFLICT"))

            assertEquals(1, revisionRepository.count())
        }

    @Test
    fun `기존 시험 주소에서 앞 자리가 렌더해도 못 읽으면 대조할 값이 없어 붙인다`() =
        scenario {
            val id = saved()
            probe.behavior = { link, rule ->
                when {
                    link.toString() == gapUrl -> read(gapUrl, 129_000, setOf(lastOriginalPriceSourceId(rule)))
                    rule.fetch == ExtractionRule.FetchMode.RENDER -> read(sampleUrl, null)
                    else -> read(sampleUrl, 80_000, setOf(lastOriginalPriceSourceId(rule)))
                }
            }

            propose(appendBody(id)).andExpect(jsonPath("$.applied").value(true))
        }

    @Test
    fun `꺼진 규칙과 할인 없음 선언이 있는 규칙에는 붙이지 않는다`() =
        scenario {
            val disabled = saved(enabled = false)
            val declared = saved("""{"host":"a.zigzag.kr","originalPrice":$existingSource,"absentOriginalPrice":"NO_DISCOUNT"}""")

            propose(appendBody(disabled)).andExpect(jsonPath("$.reason").value("RULE_DISABLED"))
            propose(appendBody(declared)).andExpect(jsonPath("$.reason").value("RULE_DECLARES_NO_DISCOUNT"))

            assertTrue(probe.calls.isEmpty())
        }

    @Test
    fun `근거 주소를 더 긴 host 의 규칙이 맡고 있으면 붙이지 않는다`() =
        scenario {
            val id = saved()
            saved("""{"host":"store.zigzag.kr","originalPrice":$existingSource}""")
            val storeUrl = "https://store.zigzag.kr/products/2"
            probe.behavior = { _, rule -> read(storeUrl, 129_000, setOf(lastOriginalPriceSourceId(rule))) }

            propose(appendBody(id, url = storeUrl)).andExpect(jsonPath("$.reason").value("OTHER_RULE_APPLIES"))
        }

    @Test
    fun `시험하는 사이 사람이 규칙을 고치면 붙이지 않는다`() =
        scenario {
            val id = saved()
            val changed = """{"host":"zigzag.kr","fetch":"RENDER"}"""
            probe.behavior = { link, rule ->
                if (link.toString() != gapUrl) {
                    jdbcTemplate.update("UPDATE extraction_rules SET rule_json = ? WHERE id = ?", changed, id)
                }
                read(link.toString(), if (link.toString() == gapUrl) 129_000 else null, setOf(lastOriginalPriceSourceId(rule)).filter { link.toString() == gapUrl }.toSet())
            }

            propose(appendBody(id)).andExpect(jsonPath("$.reason").value("RULE_CHANGED"))

            assertEquals(changed, originalPriceOf(id))
        }

    @Test
    fun `규칙이 없는 host 는 정가 자리만 적은 새 규칙을 만든다`() =
        scenario {
            probe.behavior = { _, rule -> read("https://www.zigzag.kr/catalog/products/2", 129_000, setOf(lastOriginalPriceSourceId(rule))) }

            propose(createBody("zigzag.kr")).andExpect(jsonPath("$.applied").value(true))

            val rule = ruleRepository.findAll().single()
            assertEquals("""{"host":"zigzag.kr","originalPrice":$newSource}""", rule.ruleJson)
            assertEquals(gapUrl, rule.sampleUrl)
            assertTrue(rule.enabled)
        }

    @Test
    fun `새 규칙의 host 가 문서를 받은 host 보다 넓으면 만들지 않는다`() =
        scenario {
            probe.behavior = { _, rule -> read(gapUrl, 129_000, setOf(lastOriginalPriceSourceId(rule))) }

            propose(createBody("kr")).andExpect(jsonPath("$.reason").value("INVALID_PROPOSAL"))
            propose(createBody("co.kr", url = "https://zigzag.co.kr/p/2")).andExpect(jsonPath("$.reason").value("HOST_MISMATCH"))

            assertEquals(0, ruleRepository.count())
        }

    @Test
    fun `같은 host 나 상위 host 의 규칙이 있으면 꺼져 있어도 새 규칙을 만들지 않는다`() =
        scenario {
            saved(enabled = false)

            propose(createBody("store.zigzag.kr")).andExpect(jsonPath("$.reason").value("HOST_RULE_EXISTS"))

            assertTrue(probe.calls.isEmpty())
        }

    @Test
    fun `근거 주소에 marker 규칙이 걸리면 새 규칙을 만들지 않는다`() =
        scenario {
            saved("""{"marker":"body.sixshop","currentPrice":{"css":{"selector":".price"}}}""")
            probe.behavior = { _, rule ->
                if (rule.targetCase == ExtractionRule.TargetCase.MARKER) read(gapUrl, null) else read(gapUrl, 129_000, setOf(lastOriginalPriceSourceId(rule)))
            }

            propose(createBody("zigzag.kr")).andExpect(jsonPath("$.reason").value("OTHER_RULE_APPLIES"))

            assertEquals(1, ruleRepository.count())
        }

    @Test
    fun `하루 호출 상한을 넘으면 시험 없이 거절한다`() =
        scenario {
            val id = saved(enabled = false)
            repeat(OpsBotQuota.DAILY_LIMIT.toInt()) { propose(appendBody(id)).andExpect(jsonPath("$.reason").value("RULE_DISABLED")) }

            propose(appendBody(id)).andExpect(jsonPath("$.reason").value("RATE_LIMITED"))
        }

    @Test
    fun `근거 주소가 기존 시험 주소여도 렌더한 화면의 앞 자리와 대조한다`() =
        scenario {
            val id = saved()
            probe.behavior = { _, rule ->
                if (rule.fetch == ExtractionRule.FetchMode.RENDER) {
                    read(sampleUrl, 50_000, setOf("앞 자리"))
                } else {
                    read(sampleUrl, 129_000, setOf(lastOriginalPriceSourceId(rule)))
                }
            }

            propose(appendBody(id, url = sampleUrl)).andExpect(jsonPath("$.reason").value("SAMPLE_CONFLICT"))
        }

    @Test
    fun `근거 주소에서 공통 규칙이 다른 정가를 읽으면 붙이지 않는다`() =
        scenario {
            val id = saved()
            probe.behavior = { _, rule ->
                val result = read(gapUrl, 129_000, setOf(lastOriginalPriceSourceId(rule)))
                result.copy(byCommon = result.byCommon.copy(originalPrice = 99_000))
            }

            propose(appendBody(id)).andExpect(jsonPath("$.reason").value("VALUE_MISMATCH"))
        }

    @Test
    fun `같은 새 규칙 제안을 다시 보내면 시험 없이 반영된 것으로 답한다`() =
        scenario {
            probe.behavior = { _, rule -> read(gapUrl, 129_000, setOf(lastOriginalPriceSourceId(rule))) }
            propose(createBody("zigzag.kr")).andExpect(jsonPath("$.applied").value(true))
            probe.calls.clear()

            propose(createBody("zigzag.kr")).andExpect(jsonPath("$.applied").value(true))

            assertTrue(probe.calls.isEmpty())
            assertEquals(1, ruleRepository.count())
        }

    @Test
    fun `사람 몫 알림도 토큰이 있어야 받고 이슈 번호가 없으면 보내지 않는다`() =
        scenario {
            val request = post("/admin-access/ops/notices").contentType(MediaType.APPLICATION_JSON).content("""{"summary":"차단 후보 1건"}""")

            mockMvc().perform(request).andExpect(status().isNotFound)
            mockMvc()
                .perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer test-ops-bot-token"))
                .andExpect(status().isOk)
                .andExpect(jsonPath("$.posted").value(false))
        }
}
