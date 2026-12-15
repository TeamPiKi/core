package com.depromeet.piki.product.rule

import tools.jackson.databind.node.ObjectNode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class ExtractionRuleSourcesTest {
    private val single = """{"host":"a.com","originalPrice":{"css":{"selector":"del"}}}"""
    private val appended =
        """{"host":"a.com","originalPrice":{"firstOf":{"sources":[{"css":{"selector":"del"}},{"css":{"selector":"s"}}]}}}"""

    private fun tree(json: String): ObjectNode = ExtractionRuleJson.MAPPER.readTree(json) as ObjectNode

    @Test
    fun `자리 이름은 자리 내용에서 나와 뒤에 자리를 더해도 앞 자리의 이름이 그대로다`() {
        val before = ExtractionRuleSources.of(8, tree(single))
        val after = ExtractionRuleSources.of(8, tree(appended))

        assertEquals(before.single().sourceId, after.first().sourceId)
        assertEquals(listOf(1, 2), after.map { it.order })
        assertNotEquals(after[0].sourceId, after[1].sourceId)
    }

    @Test
    fun `같은 내용이어도 규칙이나 필드가 다르면 이름이 다르다`() {
        val rule8 = ExtractionRuleSources.of(8, tree(single)).single().sourceId
        val rule9 = ExtractionRuleSources.of(9, tree(single)).single().sourceId
        val currentPrice =
            ExtractionRuleSources.of(8, tree("""{"host":"a.com","currentPrice":{"css":{"selector":"del"}}}""")).single().sourceId

        assertEquals(setOf(rule8, rule9, currentPrice).size, 3)
    }

    @Test
    fun `시험 추출에 싣는 규칙은 배포본과 같은 이름을 자리마다 달고 마지막 정가 자리의 이름을 알려 준다`() {
        val named = ExtractionRuleSources.named(8, appended)

        val published = ExtractionRuleSources.of(8, tree(appended)).map { it.sourceId }
        assertEquals(8, named.rule.id)
        assertEquals(published, named.rule.originalPrice.firstOf.sourcesList.map { it.id })
        assertEquals(published.last(), named.lastOriginalPriceSourceId())
    }

    @Test
    fun `이름을 넣으면 firstOf 안의 자리마다 들어가고 넣기 전과 같은 이름이다`() {
        val rule = tree(appended)

        val injected = ExtractionRuleSources.inject(8, rule)

        val sources = rule.get("originalPrice").get("firstOf").get("sources")
        assertEquals(injected.map { it.sourceId }, List(sources.size()) { sources.get(it).get("id").stringValue() })
        assertEquals(ExtractionRuleSources.of(8, tree(appended)), injected)
    }
}
