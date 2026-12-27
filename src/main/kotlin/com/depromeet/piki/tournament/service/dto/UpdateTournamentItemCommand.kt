package com.depromeet.piki.tournament.service.dto

import com.depromeet.piki.image.domain.ProductImage
import com.depromeet.piki.item.domain.UserInput
import java.util.UUID

data class UpdateTournamentItemCommand(
    val userId: UUID,
    val tournamentId: Long,
    val tournamentItemId: Long,
    val name: String?,
    val price: Int?,
    val originalPrice: Int?,
    val currency: String?,
    val image: ProductImage?,
) {
    fun toApplyUserInput(imageUrl: String?): ApplyTournamentUserInputCommand =
        ApplyTournamentUserInputCommand(
            userId = userId,
            tournamentId = tournamentId,
            tournamentItemId = tournamentItemId,
            userInput = UserInput(name = name, price = price, imageUrl = imageUrl, currency = currency, originalPrice = originalPrice),
        )
}
