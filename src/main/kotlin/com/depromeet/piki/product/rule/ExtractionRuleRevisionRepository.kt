package com.depromeet.piki.product.rule

interface ExtractionRuleRevisionRepository {
    fun save(entity: ExtractionRuleRevisionEntity): ExtractionRuleRevisionEntity

    fun lastRevisionId(): Long

    fun findTop20ByExtractionRuleIdOrderByIdDesc(extractionRuleId: Long): List<ExtractionRuleRevisionEntity>
}
