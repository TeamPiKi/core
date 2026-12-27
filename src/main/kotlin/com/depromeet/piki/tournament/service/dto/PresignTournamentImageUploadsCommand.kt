package com.depromeet.piki.tournament.service.dto

import com.depromeet.piki.image.domain.UploadFormat
import java.util.UUID

data class PresignTournamentImageUploadsCommand(
    val userId: UUID,
    val tournamentId: Long,
    val uploadFormats: List<UploadFormat>,
)
