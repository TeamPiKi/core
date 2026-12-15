package com.depromeet.piki.product.rule

import com.depromeet.piki.contracts.extraction.v1.ExtractionRule
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ExtractionRuleJsonTest {
    @Test
    fun `정규형은 본문에 적힌 id 를 빼고 계약의 필드만 읽히는 모양의 한 줄로 남긴다`() {
        val canonical =
            ExtractionRuleJson.canonical(
                """
                {
                  "id": 99,
                  "host": "oliveyoung.co.kr",
                  "fetch": "RENDER",
                  "currentPrice": {"css": {"selector": "[class^='GoodsDetailInfo_price__'] span"}},
                  "absentOriginalPrice": "NO_DISCOUNT"
                }
                """.trimIndent(),
            )

        // 문자열을 통째로 고정한다 — 이 모양이 바뀌면 배포본 문자열이 바뀌어 두 인스턴스가 서로 덮어쓴다
        assertEquals(
            """{"host":"oliveyoung.co.kr","fetch":"RENDER",""" +
                """"currentPrice":{"css":{"selector":"[class^='GoodsDetailInfo_price__'] span"}},""" +
                """"absentOriginalPrice":"NO_DISCOUNT"}""",
            canonical,
        )
        val rule = ExtractionRuleJson.parse(canonical)
        assertEquals(0, rule.id)
        assertEquals(ExtractionRule.FetchMode.RENDER, rule.fetch)
    }

    @Test
    fun `정규형을 다시 정규화해도 같은 문자열이다`() {
        val once =
            ExtractionRuleJson.canonical(
                """{"marker": "meta[name=\"generator\"]", "name": {"json": {"script": "script#__NEXT_DATA__", "pointer": "/props/name"}}}""",
            )

        assertEquals(once, ExtractionRuleJson.canonical(once))
    }

    @Test
    fun `firstOf 는 적힌 자리 순서를 지킨 채 정규형으로 남긴다`() {
        val canonical =
            ExtractionRuleJson.canonical(
                """
                {"host": "zigzag.kr", "originalPrice": {"firstOf": {"sources": [
                  {"json": {"script": "#__NEXT_DATA__", "pointer": "/a/max_price_info/price"}},
                  {"json": {"script": "#__NEXT_DATA__", "pointer": "/b/max_price/price"}}]}}}
                """.trimIndent(),
            )

        assertEquals(
            """{"host":"zigzag.kr","originalPrice":{"firstOf":{"sources":[""" +
                """{"json":{"script":"#__NEXT_DATA__","pointer":"/a/max_price_info/price"}},""" +
                """{"json":{"script":"#__NEXT_DATA__","pointer":"/b/max_price/price"}}]}}}""",
            canonical,
        )
    }

    @Test
    fun `firstOf 는 자리를 5개까지 받는다`() {
        ExtractionRuleJson.canonical(headingNameFirstOf(5))
    }

    @Test
    fun `필드 이름의 오타는 무시하지 않고 거절한다`() {
        val failure =
            assertFailsWith<IllegalArgumentException> {
                ExtractionRuleJson.canonical("""{"host": "oliveyoung.co.kr", "curentPrice": {"css": {"selector": ".price"}}}""")
            }

        assertEquals(true, failure.message?.contains("curentPrice"))
    }

    @Test
    fun `extractor 가 해석하지 못해 버릴 모양은 저장 전에 거절한다`() {
        listOf(
            """{"absentOriginalPrice": "NO_DISCOUNT"}""",
            """{"host": ""}""",
            """{"host": "https://www.oliveyoung.co.kr/store"}""",
            """{"host": "OliveYoung.co.kr"}""",
            """{"host": "localhost"}""",
            """{"marker": " "}""",
            """{"host": "a.com", "name": {}}""",
            """{"host": "a.com", "currentPrice": {"css": {}}}""",
            """{"host": "a.com", "name": {"json": {"script": "script", "pointer": "props/name"}}}""",
            """{"host": "a.com", "name": {"json": {"script": "", "pointer": "/props/name"}}}""",
            """{"host": "a.com", "name": {"css": {"selector": "${"div > ".repeat(200)}div"}}}""",
            """{"host": "a.com", "fetch": 5}""",
            """{"host": "a.com", "name": {"firstOf": {}}}""",
            headingNameFirstOf(1),
            headingNameFirstOf(6),
            // 자리 이름은 배포할 때 붙는다. 같은 자리 둘은 이름이 겹친다
            """{"host": "a.com", "name": {"css": {"selector": "h1"}, "id": "x"}}""",
            """{"host": "a.com", "name": {"firstOf": {"sources": [{"css": {"selector": "h1"}, "id": "x"}, {"css": {"selector": "h2"}}]}}}""",
            """{"host": "a.com", "name": {"firstOf": {"sources": [{"css": {"selector": "h1"}}, {"css": {"selector": "h1"}}]}}}""",
            """{"host": "a.com", "name": {"firstOf": {"sources": [{"css": {"selector": "h1"}}, {"firstOf": {"sources": [{"css": {"selector": "h2"}}, {"css": {"selector": "h3"}}]}}]}}}""",
            """{"host": "a.com", "name": {"firstOf": {"sources": [{"css": {"selector": "h1"}}, {"json": {"script": "script", "pointer": "props"}}]}}}""",
            """{"host": "a.com"}""",
            """{"marker": "meta[name='generator']", "fetch": "FETCH_MODE_UNSPECIFIED"}""",
            """{"host": "a.com", "fetch": "BROWSER"}""",
            """{"host": "oliveyoung.co.kr"""",
            "올리브영",
        ).forEach { input ->
            assertFailsWith<IllegalArgumentException>("거절해야 하는 입력: $input") { ExtractionRuleJson.canonical(input) }
        }
    }

    @Test
    fun `정가 자리를 더하면 자리 수에 따라 단일 자리나 firstOf 끝으로 붙는다`() {
        val a = """{"json":{"script":"#__NEXT_DATA__","pointer":"/a"}}"""
        val b = """{"css":{"selector":"del"}}"""
        val c = """{"json":{"script":"#__NEXT_DATA__","pointer":"/c"}}"""

        val single = ExtractionRuleJson.appendOriginalPriceSource("""{"host": "zigzag.kr", "fetch": "RENDER"}""", a)
        val wrapped = ExtractionRuleJson.appendOriginalPriceSource(single, b)
        val appended = ExtractionRuleJson.appendOriginalPriceSource(wrapped, c)

        assertEquals("""{"host":"zigzag.kr","fetch":"RENDER","originalPrice":$a}""", single)
        assertEquals("""{"host":"zigzag.kr","fetch":"RENDER","originalPrice":{"firstOf":{"sources":[$a,$b]}}}""", wrapped)
        assertEquals("""{"host":"zigzag.kr","fetch":"RENDER","originalPrice":{"firstOf":{"sources":[$a,$b,$c]}}}""", appended)
    }

    @Test
    fun `이미 있는 자리나 상한을 넘기는 자리나 firstOf 는 더하지 않는다`() {
        val full =
            """{"host": "a.com", "originalPrice": {"firstOf": {"sources": [""" +
                (1..5).joinToString(", ") { """{"css": {"selector": "del.p$it"}}""" } + "]}}}"

        listOf(
            """{"host": "a.com", "originalPrice": {"css": {"selector": "del"}}}""" to """{"css": {"selector": "del"}}""",
            full to """{"css": {"selector": "del.p6"}}""",
            """{"host": "a.com"}""" to """{"firstOf": {"sources": [{"css": {"selector": "a"}}, {"css": {"selector": "b"}}]}}""",
            """{"host": "a.com"}""" to """{"css": {}}""",
            """{"host": "a.com"}""" to "",
            """{"host": "a.com"}""" to """{"selector": "del"}""",
            """{"host": "a.com"}""" to """{"css": {"selector": "del"}, "id": "x"}""",
        ).forEach { (rule, source) ->
            assertFailsWith<IllegalArgumentException>("거절해야 하는 자리: $source") {
                ExtractionRuleJson.appendOriginalPriceSource(rule, source)
            }
        }
    }

    private fun headingNameFirstOf(count: Int): String {
        val sources = (1..count).joinToString(", ") { """{"css": {"selector": "h$it"}}""" }
        return """{"host": "a.com", "name": {"firstOf": {"sources": [$sources]}}}"""
    }

    @Test
    fun `정가 자리 하나로 새 host 규칙의 본문을 만들고 자리에 firstOf 나 id 가 있으면 거절한다`() {
        val source = """{"css":{"selector":"del"}}"""

        assertEquals("""{"host":"a.com","originalPrice":$source}""", ExtractionRuleJson.originalPriceOnly("a.com", source))
        assertFailsWith<IllegalArgumentException> { ExtractionRuleJson.originalPriceOnly("a.com", """{"css":{"selector":"del"},"id":"x"}""") }
        assertFailsWith<IllegalArgumentException> {
            ExtractionRuleJson.originalPriceOnly("a.com", """{"firstOf":{"sources":[$source,{"css":{"selector":"s"}}]}}""")
        }
        assertFailsWith<IllegalArgumentException> { ExtractionRuleJson.originalPriceOnly("https://a.com", source) }
    }

    @Test
    fun `규칙에 같은 정가 자리가 있는지는 자리 하나짜리와 firstOf 둘 다에서 본다`() {
        val source = """{"css":{"selector":"del"}}"""
        val other = """{"css":{"selector":"s"}}"""

        assertTrue(ExtractionRuleJson.hasOriginalPriceSource("""{"host":"a.com","originalPrice":$source}""", source))
        assertTrue(ExtractionRuleJson.hasOriginalPriceSource("""{"host":"a.com","originalPrice":{"firstOf":{"sources":[$other,$source]}}}""", source))
        assertFalse(ExtractionRuleJson.hasOriginalPriceSource("""{"host":"a.com","originalPrice":$other}""", source))
        assertFalse(ExtractionRuleJson.hasOriginalPriceSource("""{"host":"a.com","fetch":"RENDER"}""", source))
    }
}
