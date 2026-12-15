package com.depromeet.piki.product.rule

import com.depromeet.piki.contracts.extraction.v1.ExtractionRule
import com.depromeet.piki.contracts.extraction.v1.FieldSource
import com.depromeet.piki.contracts.extraction.v1.FirstOf
import com.google.protobuf.InvalidProtocolBufferException
import com.google.protobuf.util.JsonFormat
import tools.jackson.core.JacksonException
import tools.jackson.databind.json.JsonMapper

// 규칙 본문의 입력 경계. 사람이 쓴 JSON 을 계약 모양으로 읽어 보고, 저장할 정규형을 만든다.
//
// extractor 는 해석하지 못하는 규칙을 그 규칙만 조용히 버린다(TeamPiKi/infra contracts/extraction-api.md 7절).
// 그래서 여기서 통과시킨 규칙이 저쪽에서 버려지면 "저장했는데 적용이 안 됨" 이 된다. 문서만으로 판정되는 모양은
// 여기서 거절하고, 선택자 문법처럼 문서를 읽어 봐야 아는 것은 저장 전 시험 추출이 본다.
internal object ExtractionRuleJson {
    // 모르는 필드를 무시하지 않는다 — 필드 이름의 오타가 "출처를 적지 않음" 으로 조용히 읽히면 안 된다.
    private val parser = JsonFormat.parser()
    private val printer = JsonFormat.printer().omittingInsignificantWhitespace()

    // 배포본 문자열이 이 매퍼의 출력으로 정해진다. 전역 ObjectMapper 빈을 쓰면 그 설정이 바뀔 때 같은 DB 에서 다른
    // 문자열이 나와, blue-green 두 인스턴스가 대조 주기마다 서로 덮어쓴다.
    val MAPPER: JsonMapper = JsonMapper.builder().build()

    private val HOST = Regex("[a-z0-9_-]+(\\.[a-z0-9_-]+)+")
    private const val EXPRESSION_MAX_LENGTH = 500

    // 정본은 계약(extraction.proto)의 FirstOf
    private const val FIRST_OF_SOURCES_MIN = 2
    private const val FIRST_OF_SOURCES_MAX = 5

    private const val MESSAGE_SOURCE_ID = "자리에는 id 를 적지 않습니다. 자리 이름은 배포할 때 붙습니다."

    // 정규형은 id 를 뺀다. id 는 행의 PK 가 원장이라 본문에 적힌 값과 어긋날 수 있다.
    fun canonical(rawJson: String): String {
        val rule = parse(rawJson)
        validateTarget(rule)
        require(rule.fetch != ExtractionRule.FetchMode.UNRECOGNIZED) { "fetch 값을 읽지 못했습니다." }
        require(rule.absentOriginalPrice != ExtractionRule.AbsentOriginalPrice.UNRECOGNIZED) {
            "absentOriginalPrice 값을 읽지 못했습니다."
        }
        require(doesSomething(rule)) { "규칙이 하는 일이 없습니다. 필드의 출처·fetch·absentOriginalPrice 가운데 하나는 적어 주세요." }
        if (rule.hasName()) validateSources(rule.name, "name")
        if (rule.hasImageUrl()) validateSources(rule.imageUrl, "imageUrl")
        if (rule.hasCurrentPrice()) validateSources(rule.currentPrice, "currentPrice")
        if (rule.hasOriginalPrice()) validateSources(rule.originalPrice, "originalPrice")
        // 계약 프린터는 = 와 ' 를 =·' 로 찍는다. 편집 화면에 그대로 보이므로 읽히는 모양으로 다시 쓴다
        val canonical = MAPPER.writeValueAsString(MAPPER.readTree(printer.print(rule.toBuilder().clearId())))
        require(canonical.length <= ExtractionRuleEntity.RULE_JSON_MAX_LENGTH) {
            "규칙이 너무 깁니다 (${ExtractionRuleEntity.RULE_JSON_MAX_LENGTH}자 이내)."
        }
        return canonical
    }

    // 새 자리는 끝에 붙인다. 앞 자리가 판매가 이상의 정가를 읽는 문서는 뒤에 자리를 더해도 결과가 같아
    // (TeamPiKi/infra contracts/extraction-api.md 7절), 바뀌는 것은 앞 자리가 정가를 못 읽던 문서뿐이다.
    fun appendOriginalPriceSource(
        rawRuleJson: String,
        rawSourceJson: String,
    ): String {
        val rule = parse(rawRuleJson)
        val added = parseSource(rawSourceJson)
        validateSource(added, "더할 정가 자리")
        val existing = if (rule.hasOriginalPrice()) sourcesOf(rule.originalPrice) else emptyList()
        require(added !in existing) { "이미 있는 정가 자리입니다." }
        require(existing.size < FIRST_OF_SOURCES_MAX) {
            "정가 자리가 이미 ${FIRST_OF_SOURCES_MAX}개라 더할 수 없습니다. JSON 에서 안 쓰는 자리를 지운 뒤 더해 주세요."
        }
        val sources = existing + added
        val merged = sources.singleOrNull() ?: FieldSource.newBuilder().setFirstOf(FirstOf.newBuilder().addAllSources(sources)).build()
        return canonical(printer.print(rule.toBuilder().setOriginalPrice(merged)))
    }

    fun hasOriginalPriceSource(
        rawRuleJson: String,
        rawSourceJson: String,
    ): Boolean {
        val rule = parse(rawRuleJson)
        return rule.hasOriginalPrice() && parseSource(rawSourceJson) in sourcesOf(rule.originalPrice)
    }

    fun originalPriceOnly(
        host: String,
        rawSourceJson: String,
    ): String {
        val source = parseSource(rawSourceJson)
        validateSource(source, "정가 자리")
        return canonical(printer.print(ExtractionRule.newBuilder().setHost(host).setOriginalPrice(source)))
    }

    private fun sourcesOf(source: FieldSource): List<FieldSource> =
        if (source.sourceCase == FieldSource.SourceCase.FIRST_OF) source.firstOf.sourcesList else listOf(source)

    private fun parseSource(rawJson: String): FieldSource {
        val builder = FieldSource.newBuilder()
        try {
            parser.merge(rawJson, builder)
        } catch (e: InvalidProtocolBufferException) {
            throw IllegalArgumentException("정가 자리 JSON 을 읽지 못했습니다: ${e.message}")
        }
        return builder.build()
    }

    // 편집 화면용. 저장된 한 줄을 사람이 고치기 쉬운 모양으로 편다. 읽지 못하면(손으로 넣은 행) 그대로 돌려준다
    fun pretty(json: String): String =
        try {
            MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(MAPPER.readTree(json))
        } catch (e: JacksonException) {
            json
        }

    fun parse(rawJson: String): ExtractionRule {
        val builder = ExtractionRule.newBuilder()
        try {
            parser.merge(rawJson, builder)
        } catch (e: InvalidProtocolBufferException) {
            throw IllegalArgumentException("규칙 JSON 을 읽지 못했습니다: ${e.message}")
        }
        return builder.build()
    }

    // 아무 값도 바꾸지 않는 규칙. 시험 추출에 실으면 공통 규칙이 그 페이지에서 읽는 값만 돌아온다
    fun hostOnly(host: String): ExtractionRule {
        val rule = ExtractionRule.newBuilder().setHost(host).build()
        validateTarget(rule)
        return rule
    }

    // 대상만 적은 규칙은 extractor 의 시험 추출을 "적용됨" 으로 통과하지만 아무 값도 바꾸지 않는다.
    private fun doesSomething(rule: ExtractionRule): Boolean =
        rule.hasName() ||
            rule.hasImageUrl() ||
            rule.hasCurrentPrice() ||
            rule.hasOriginalPrice() ||
            rule.fetch == ExtractionRule.FetchMode.RENDER ||
            rule.absentOriginalPrice == ExtractionRule.AbsentOriginalPrice.NO_DISCOUNT

    private fun validateTarget(rule: ExtractionRule) {
        when (rule.targetCase) {
            ExtractionRule.TargetCase.HOST ->
                require(HOST.matches(rule.host)) { "host 는 소문자 도메인만 적어 주세요 (스킴·경로 제외, 예: oliveyoung.co.kr)" }
            ExtractionRule.TargetCase.MARKER -> validateExpression(rule.marker, "marker 의 선택자")
            ExtractionRule.TargetCase.TARGET_NOT_SET ->
                throw IllegalArgumentException("대상(host 또는 marker)을 적어 주세요.")
        }
    }

    private fun validateSources(
        source: FieldSource,
        field: String,
    ) {
        if (source.sourceCase != FieldSource.SourceCase.FIRST_OF) {
            validateSource(source, field)
            return
        }
        require(source.id.isEmpty()) { MESSAGE_SOURCE_ID }
        val candidates = source.firstOf.sourcesList
        require(candidates.size in FIRST_OF_SOURCES_MIN..FIRST_OF_SOURCES_MAX) {
            "$field 의 firstOf 에는 자리를 ${FIRST_OF_SOURCES_MIN}개 이상 ${FIRST_OF_SOURCES_MAX}개 이하로 적어 주세요."
        }
        // 자리 이름이 내용에서 나오므로 같은 자리 둘은 이름이 겹친다(ExtractionRuleSources)
        require(candidates.distinct().size == candidates.size) { "$field 의 firstOf 에 같은 자리가 두 번 있습니다." }
        candidates.forEachIndexed { index, candidate -> validateSource(candidate, "$field 의 ${index + 1}번째 자리") }
    }

    private fun validateSource(
        source: FieldSource,
        field: String,
    ) {
        require(source.id.isEmpty()) { MESSAGE_SOURCE_ID }
        when (source.sourceCase) {
            FieldSource.SourceCase.CSS -> validateExpression(source.css.selector, "$field 의 선택자")
            FieldSource.SourceCase.JSON -> {
                validateExpression(source.json.script, "$field 의 script 선택자")
                validateExpression(source.json.pointer, "$field 의 pointer")
                require(source.json.pointer.startsWith("/")) { "$field 의 pointer 는 / 로 시작해야 합니다." }
            }
            FieldSource.SourceCase.FIRST_OF ->
                throw IllegalArgumentException("$field 에는 firstOf 를 넣을 수 없습니다.")
            FieldSource.SourceCase.SOURCE_NOT_SET ->
                throw IllegalArgumentException("$field 의 출처(css 또는 json)를 적어 주세요.")
        }
    }

    private fun validateExpression(
        value: String,
        name: String,
    ) {
        require(value.isNotBlank()) { "$name 이(가) 비었습니다." }
        require(value.length <= EXPRESSION_MAX_LENGTH) { "$name 은(는) ${EXPRESSION_MAX_LENGTH}자를 초과할 수 없습니다." }
    }
}
