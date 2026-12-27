package com.depromeet.piki.product.source

interface SourcePlatformRepository {
    fun saveAndFlush(entity: SourcePlatformEntity): SourcePlatformEntity

    fun findByDomain(domain: String): SourcePlatformEntity?

    fun existsByDomain(domain: String): Boolean

    fun findAll(): List<SourcePlatformEntity>

    fun delete(entity: SourcePlatformEntity)
}
