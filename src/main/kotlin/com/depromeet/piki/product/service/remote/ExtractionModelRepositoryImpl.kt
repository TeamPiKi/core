package com.depromeet.piki.product.service.remote

import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

@Repository
class ExtractionModelRepositoryImpl(
    private val extractionModelJpaRepository: ExtractionModelJpaRepository,
) : ExtractionModelRepository {
    override fun save(entity: ExtractionModelEntity): ExtractionModelEntity = extractionModelJpaRepository.save(entity)

    override fun findByTarget(target: String): ExtractionModelEntity? = extractionModelJpaRepository.findByIdOrNull(target)

    override fun findAll(): List<ExtractionModelEntity> = extractionModelJpaRepository.findAll()

    override fun delete(entity: ExtractionModelEntity) {
        extractionModelJpaRepository.delete(entity)
    }
}
