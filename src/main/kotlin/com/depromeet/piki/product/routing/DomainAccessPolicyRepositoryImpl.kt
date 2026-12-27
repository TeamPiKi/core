package com.depromeet.piki.product.routing

import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

@Repository
class DomainAccessPolicyRepositoryImpl(
    private val domainAccessPolicyJpaRepository: DomainAccessPolicyJpaRepository,
) : DomainAccessPolicyRepository {
    override fun saveAndFlush(entity: DomainAccessPolicyEntity): DomainAccessPolicyEntity =
        domainAccessPolicyJpaRepository.saveAndFlush(entity)

    override fun findByDomain(domain: String): DomainAccessPolicyEntity? = domainAccessPolicyJpaRepository.findByIdOrNull(domain)

    override fun existsByDomain(domain: String): Boolean = domainAccessPolicyJpaRepository.existsById(domain)

    override fun findAll(): List<DomainAccessPolicyEntity> = domainAccessPolicyJpaRepository.findAll()

    override fun delete(entity: DomainAccessPolicyEntity) {
        domainAccessPolicyJpaRepository.delete(entity)
    }
}
