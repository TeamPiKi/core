package com.depromeet.piki.product.service.remote

interface ExtractionModelRepository {
    fun save(entity: ExtractionModelEntity): ExtractionModelEntity

    fun findByTarget(target: String): ExtractionModelEntity?

    fun findAll(): List<ExtractionModelEntity>

    fun delete(entity: ExtractionModelEntity)
}
