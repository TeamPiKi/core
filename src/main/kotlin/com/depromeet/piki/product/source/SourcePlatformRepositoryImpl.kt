package com.depromeet.piki.product.source

import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

@Repository
class SourcePlatformRepositoryImpl(
    private val sourcePlatformJpaRepository: SourcePlatformJpaRepository,
) : SourcePlatformRepository {
    override fun saveAndFlush(entity: SourcePlatformEntity): SourcePlatformEntity =
        sourcePlatformJpaRepository.saveAndFlush(entity)

    override fun findByDomain(domain: String): SourcePlatformEntity? = sourcePlatformJpaRepository.findByIdOrNull(domain)

    override fun existsByDomain(domain: String): Boolean = sourcePlatformJpaRepository.existsById(domain)

    override fun findAll(): List<SourcePlatformEntity> = sourcePlatformJpaRepository.findAll()

    override fun delete(entity: SourcePlatformEntity) {
        sourcePlatformJpaRepository.delete(entity)
    }
}
