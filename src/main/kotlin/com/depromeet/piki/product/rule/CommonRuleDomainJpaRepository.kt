package com.depromeet.piki.product.rule

import org.springframework.data.jpa.repository.JpaRepository

interface CommonRuleDomainJpaRepository : JpaRepository<CommonRuleDomainEntity, Long> {
    fun findByDomain(domain: String): CommonRuleDomainEntity?
}
