package com.depromeet.piki.common.ratelimit

import org.springframework.data.jpa.repository.JpaRepository

interface ItemQuotaSettingsJpaRepository : JpaRepository<ItemQuotaSettingsEntity, Byte>
