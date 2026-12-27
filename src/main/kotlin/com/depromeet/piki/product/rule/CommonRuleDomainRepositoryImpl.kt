package com.depromeet.piki.product.rule

import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

@Repository
class CommonRuleDomainRepositoryImpl(
    private val commonRuleDomainJpaRepository: CommonRuleDomainJpaRepository,
) : CommonRuleDomainRepository {
    override fun saveAndFlush(entity: CommonRuleDomainEntity): CommonRuleDomainEntity =
        commonRuleDomainJpaRepository.saveAndFlush(entity)

    override fun findById(id: Long): CommonRuleDomainEntity? = commonRuleDomainJpaRepository.findByIdOrNull(id)

    override fun findByDomain(domain: String): CommonRuleDomainEntity? = commonRuleDomainJpaRepository.findByDomain(domain)

    override fun findAll(): List<CommonRuleDomainEntity> = commonRuleDomainJpaRepository.findAll()

    override fun delete(entity: CommonRuleDomainEntity) {
        commonRuleDomainJpaRepository.delete(entity)
    }
}
