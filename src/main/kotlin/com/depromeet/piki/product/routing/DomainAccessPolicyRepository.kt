package com.depromeet.piki.product.routing

interface DomainAccessPolicyRepository {
    fun saveAndFlush(entity: DomainAccessPolicyEntity): DomainAccessPolicyEntity

    fun findByDomain(domain: String): DomainAccessPolicyEntity?

    fun existsByDomain(domain: String): Boolean

    fun findAll(): List<DomainAccessPolicyEntity>

    fun delete(entity: DomainAccessPolicyEntity)
}
