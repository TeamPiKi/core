package com.depromeet.piki.tournament.service.dto

data class StartTournamentItemResult(
    val tournamentItemId: Long,
    val name: String?,
    val price: Int?,
    val originalPrice: Int?,
    val discountRate: Int?,
    val currency: String?,
    val imageUrl: String?,
)
