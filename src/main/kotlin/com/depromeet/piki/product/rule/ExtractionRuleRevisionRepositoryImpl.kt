package com.depromeet.piki.product.rule

import org.springframework.stereotype.Repository

@Repository
class ExtractionRuleRevisionRepositoryImpl(
    private val extractionRuleRevisionJpaRepository: ExtractionRuleRevisionJpaRepository,
) : ExtractionRuleRevisionRepository {
    override fun save(entity: ExtractionRuleRevisionEntity): ExtractionRuleRevisionEntity =
        extractionRuleRevisionJpaRepository.save(entity)

    override fun lastRevisionId(): Long = extractionRuleRevisionJpaRepository.lastRevisionId()

    override fun findTop20ByExtractionRuleIdOrderByIdDesc(extractionRuleId: Long): List<ExtractionRuleRevisionEntity> =
        extractionRuleRevisionJpaRepository.findTop20ByExtractionRuleIdOrderByIdDesc(extractionRuleId)
}
