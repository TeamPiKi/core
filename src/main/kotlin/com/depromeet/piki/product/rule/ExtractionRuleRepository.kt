package com.depromeet.piki.product.rule

interface ExtractionRuleRepository {
    fun save(entity: ExtractionRuleEntity): ExtractionRuleEntity

    fun findById(id: Long): ExtractionRuleEntity?

    fun findForUpdate(id: Long): ExtractionRuleEntity?

    fun findAll(): List<ExtractionRuleEntity>

    fun findAllByEnabledTrueOrderByIdAsc(): List<ExtractionRuleEntity>

    fun delete(entity: ExtractionRuleEntity)
}
