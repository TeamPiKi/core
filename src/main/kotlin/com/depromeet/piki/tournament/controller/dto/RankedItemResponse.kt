package com.depromeet.piki.tournament.controller.dto

import com.depromeet.piki.tournament.service.dto.RankedItemResult
import com.fasterxml.jackson.annotation.JsonInclude

@JsonInclude(JsonInclude.Include.NON_NULL)
data class RankedItemResponse(
    val rank: Int,
    val tournamentItemId: Long,
    val itemId: Long,
    val name: String?,
    val price: Int?,
    val originalPrice: Int?,
    val discountRate: Int?,
    val currency: String?,
    val imageUrl: String?,
) {
    companion object {
        fun from(r: RankedItemResult): RankedItemResponse =
            RankedItemResponse(
                rank = r.rank,
                tournamentItemId = r.tournamentItemId,
                itemId = r.itemId,
                name = r.name,
                price = r.price,
                originalPrice = r.originalPrice,
                discountRate = r.discountRate,
                currency = r.currency,
                imageUrl = r.imageUrl,
            )
    }
}
