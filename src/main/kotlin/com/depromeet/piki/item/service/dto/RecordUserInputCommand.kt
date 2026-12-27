package com.depromeet.piki.item.service.dto

import com.depromeet.piki.item.domain.ItemSlot
import com.depromeet.piki.item.domain.UserInputValues
import java.util.UUID

data class RecordUserInputCommand(
    val slot: ItemSlot,
    val itemId: Long?,
    val values: UserInputValues,
    val createdBy: UUID,
)
