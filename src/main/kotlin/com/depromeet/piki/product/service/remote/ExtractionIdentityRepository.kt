package com.depromeet.piki.product.service.remote

interface ExtractionIdentityRepository {
    fun save(entity: ExtractionIdentityEntity): ExtractionIdentityEntity

    fun find(): ExtractionIdentityEntity?

    fun delete()
}
