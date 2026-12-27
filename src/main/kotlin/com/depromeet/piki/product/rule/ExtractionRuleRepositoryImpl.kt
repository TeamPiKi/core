package com.depromeet.piki.product.rule

import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

@Repository
class ExtractionRuleRepositoryImpl(
    private val extractionRuleJpaRepository: ExtractionRuleJpaRepository,
) : ExtractionRuleRepository {
    override fun save(entity: ExtractionRuleEntity): ExtractionRuleEntity = extractionRuleJpaRepository.save(entity)

    override fun findById(id: Long): ExtractionRuleEntity? = extractionRuleJpaRepository.findByIdOrNull(id)

    override fun findForUpdate(id: Long): ExtractionRuleEntity? = extractionRuleJpaRepository.findForUpdate(id)

    override fun findAll(): List<ExtractionRuleEntity> = extractionRuleJpaRepository.findAll()

    override fun findAllByEnabledTrueOrderByIdAsc(): List<ExtractionRuleEntity> =
        extractionRuleJpaRepository.findAllByEnabledTrueOrderByIdAsc()

    override fun delete(entity: ExtractionRuleEntity) {
        extractionRuleJpaRepository.delete(entity)
    }
}
