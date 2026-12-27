package com.depromeet.piki.item.service.dto

import com.depromeet.piki.product.service.ProductSnapshot

data class ApplyExtractedCommand(
    val requestId: Long,
    val extracted: ProductSnapshot,
)
