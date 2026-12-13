package com.depromeet.piki.product.rule

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import java.time.Duration
import java.time.LocalDateTime

// 몰별 규칙의 자리마다 마지막으로 값을 읽은 때. 자리 이름은 ExtractionRuleSources 가 만든다.
//
// 행은 배포할 때만 생기고 추출 결과를 받을 때는 갱신만 한다. dev 도 운영 배포본에서 나온 이름을 결과로 받는데
// (extractor 한 대가 운영 배포본만 읽음), 대개 그 이름의 행이 dev 에 없어 바뀌지 않는다. 규칙 id 와 자리가 운영과
// 같은 dev 규칙은 운영 결과로 갱신될 수 있고, 영향은 dev 화면뿐이다.
@Repository
class ExtractionRuleSourceRepository(
    private val jdbcTemplate: NamedParameterJdbcTemplate,
) {
    fun register(
        sources: List<RuleSourceKey>,
        now: LocalDateTime,
    ) {
        if (sources.isEmpty()) return
        jdbcTemplate.batchUpdate(
            "INSERT IGNORE INTO extraction_rule_sources (source_id, extraction_rule_id, created_at) VALUES (:sourceId, :ruleId, :now)",
            sources
                .map { MapSqlParameterSource().addValue("sourceId", it.sourceId).addValue("ruleId", it.extractionRuleId).addValue("now", now) }
                .toTypedArray(),
        )
    }

    // 화면의 단위가 일이라 한 시간 안의 다시 읽힘은 쓰지 않는다. 결과 한 건마다 쓰기가 생기지 않게 하려는 것
    fun markRead(
        sourceIds: Collection<String>,
        now: LocalDateTime,
    ) {
        if (sourceIds.isEmpty()) return
        jdbcTemplate.update(
            """
            UPDATE extraction_rule_sources SET last_read_at = :now
            WHERE source_id IN (:sourceIds) AND (last_read_at IS NULL OR last_read_at < :staleBefore)
            """.trimIndent(),
            MapSqlParameterSource()
                .addValue("now", now)
                .addValue("sourceIds", sourceIds)
                .addValue("staleBefore", now.minus(READ_RESOLUTION)),
        )
    }

    fun findUsage(sourceIds: Collection<String>): Map<String, RuleSourceUsage> {
        if (sourceIds.isEmpty()) return emptyMap()
        return jdbcTemplate
            .query(
                "SELECT source_id, created_at, last_read_at FROM extraction_rule_sources WHERE source_id IN (:sourceIds)",
                MapSqlParameterSource("sourceIds", sourceIds),
            ) { rs, _ ->
                RuleSourceUsage(
                    sourceId = rs.getString("source_id"),
                    createdAt = rs.getObject("created_at", LocalDateTime::class.java),
                    lastReadAt = rs.getObject("last_read_at", LocalDateTime::class.java),
                )
            }.associateBy { it.sourceId }
    }

    companion object {
        private val READ_RESOLUTION: Duration = Duration.ofHours(1)
    }
}

// createdAt 은 이 자리의 기록을 시작한 때(이 기능 전에 있던 자리는 첫 배포 시각)
data class RuleSourceUsage(
    val sourceId: String,
    val createdAt: LocalDateTime,
    val lastReadAt: LocalDateTime?,
)
