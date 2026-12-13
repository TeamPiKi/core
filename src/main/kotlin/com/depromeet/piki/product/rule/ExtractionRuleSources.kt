package com.depromeet.piki.product.rule

import tools.jackson.databind.node.ArrayNode
import tools.jackson.databind.node.ObjectNode
import java.security.MessageDigest
import java.util.HexFormat

// 몰별 규칙의 자리(FieldSource)마다 붙이는 이름. extractor 는 값을 읽은 자리의 이름을 결과에 돌려준다
// (TeamPiKi/infra contracts/extraction-api.md 7절 읽기).
//
// 이름은 규칙 id·필드·자리 내용에서 나온다. 저장 본문에 이름을 두면 사람이 JSON 을 고칠 때마다 맞춰야 하고, 순번으로
// 두면 자리를 더하거나 지울 때 다른 자리의 기록과 섞인다. 내용이 같으면 리비전이 바뀌어도 같은 이름이라 기록이 이어진다.
internal object ExtractionRuleSources {
    private val FIELDS = listOf("name", "imageUrl", "currentPrice", "originalPrice")
    private const val ID_LENGTH = 16

    // order 는 그 필드 안에서 시도하는 순서(1부터)
    data class Source(
        val sourceId: String,
        val field: String,
        val order: Int,
        val json: String,
    )

    fun of(
        ruleId: Long,
        rule: ObjectNode,
    ): List<Source> = positions(ruleId, rule).map { it.second }

    // 본문 트리의 자리마다 이름을 넣는다. 배포본을 만들 때만 쓰고 저장 본문에는 넣지 않는다
    fun inject(
        ruleId: Long,
        rule: ObjectNode,
    ): List<Source> =
        positions(ruleId, rule).map { (node, source) ->
            node.put("id", source.sourceId)
            source
        }

    // 이름을 넣기 전에 자리 문자열을 모두 만든다. 넣은 뒤에 만들면 이름이 든 문자열이 해시에 들어간다
    private fun positions(
        ruleId: Long,
        rule: ObjectNode,
    ): List<Pair<ObjectNode, Source>> =
        FIELDS.flatMap { field ->
            val node = rule.get(field) as? ObjectNode ?: return@flatMap emptyList()
            val candidates = node.get("firstOf")?.get("sources") as? ArrayNode
            val sources = candidates?.filterIsInstance<ObjectNode>() ?: listOf(node)
            sources.mapIndexed { index, source ->
                val json = ExtractionRuleJson.MAPPER.writeValueAsString(source)
                source to Source(idOf(ruleId, field, json), field, index + 1, json)
            }
        }

    private fun idOf(
        ruleId: Long,
        field: String,
        json: String,
    ): String =
        HexFormat
            .of()
            .formatHex(MessageDigest.getInstance("SHA-256").digest("$ruleId\n$field\n$json".toByteArray()))
            .take(ID_LENGTH)
}
