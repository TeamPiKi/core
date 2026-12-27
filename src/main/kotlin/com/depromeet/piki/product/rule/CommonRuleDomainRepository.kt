package com.depromeet.piki.product.rule

interface CommonRuleDomainRepository {
    fun saveAndFlush(entity: CommonRuleDomainEntity): CommonRuleDomainEntity

    fun findById(id: Long): CommonRuleDomainEntity?

    fun findByDomain(domain: String): CommonRuleDomainEntity?

    fun findAll(): List<CommonRuleDomainEntity>

    fun delete(entity: CommonRuleDomainEntity)
}
