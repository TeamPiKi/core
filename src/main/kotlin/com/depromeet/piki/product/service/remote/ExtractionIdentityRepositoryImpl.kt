package com.depromeet.piki.product.service.remote

import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

@Repository
class ExtractionIdentityRepositoryImpl(
    private val extractionIdentityJpaRepository: ExtractionIdentityJpaRepository,
) : ExtractionIdentityRepository {
    override fun save(entity: ExtractionIdentityEntity): ExtractionIdentityEntity = extractionIdentityJpaRepository.save(entity)

    override fun find(): ExtractionIdentityEntity? =
        extractionIdentityJpaRepository.findByIdOrNull(ExtractionIdentityEntity.SINGLE_ROW_ID)

    override fun delete() {
        extractionIdentityJpaRepository.deleteById(ExtractionIdentityEntity.SINGLE_ROW_ID)
    }
}
