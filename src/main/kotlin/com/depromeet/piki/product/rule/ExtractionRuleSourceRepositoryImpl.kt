package com.depromeet.piki.product.rule

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import java.time.Duration
import java.time.LocalDateTime

@Repository
class ExtractionRuleSourceRepositoryImpl(
    private val jdbcTemplate: NamedParameterJdbcTemplate,
) : ExtractionRuleSourceRepository {
    override fun register(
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
    override fun markRead(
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

    override fun findUsage(sourceIds: Collection<String>): Map<String, RuleSourceUsage> {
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
