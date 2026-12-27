package com.depromeet.piki.common.ratelimit

interface ItemQuotaSettingsRepository {
    fun save(entity: ItemQuotaSettingsEntity): ItemQuotaSettingsEntity

    fun find(): ItemQuotaSettingsEntity?

    fun delete()
}
