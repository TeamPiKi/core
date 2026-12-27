package com.depromeet.piki.common.ratelimit

import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Repository

@Repository
class ItemQuotaSettingsRepositoryImpl(
    private val itemQuotaSettingsJpaRepository: ItemQuotaSettingsJpaRepository,
) : ItemQuotaSettingsRepository {
    override fun save(entity: ItemQuotaSettingsEntity): ItemQuotaSettingsEntity = itemQuotaSettingsJpaRepository.save(entity)

    override fun find(): ItemQuotaSettingsEntity? =
        itemQuotaSettingsJpaRepository.findByIdOrNull(ItemQuotaSettingsEntity.SINGLE_ROW_ID)

    override fun delete() {
        itemQuotaSettingsJpaRepository.deleteById(ItemQuotaSettingsEntity.SINGLE_ROW_ID)
    }
}
