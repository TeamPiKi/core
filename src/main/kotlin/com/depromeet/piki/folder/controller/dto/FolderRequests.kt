package com.depromeet.piki.folder.controller.dto

import com.depromeet.piki.folder.domain.FolderException
import com.depromeet.piki.folder.domain.FolderName
import com.depromeet.piki.folder.domain.FolderWishIds
import com.depromeet.piki.folder.domain.FolderWishSelection
import com.depromeet.piki.folder.service.dto.ChangeFolderVisibilityCommand
import com.depromeet.piki.folder.service.dto.CreateFolderCommand
import com.depromeet.piki.folder.service.dto.MoveFolderWishesCommand
import com.depromeet.piki.folder.service.dto.PutFolderWishesCommand
import com.depromeet.piki.folder.service.dto.RenameFolderCommand
import io.swagger.v3.oas.annotations.media.ArraySchema
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotNull
import java.util.UUID

// 이름·개수 규칙은 값 객체가 맡아 FOLDER code 로 거절한다. Bean Validation 을 두지 않는 이유는
// 같은 규칙이 COMMON-INVALID-INPUT 과 FOLDER code 로 갈려 나가지 않게 하기 위해서다
@Schema(description = "폴더 만들기·이름 바꾸기 요청")
data class FolderNameRequest(
    @field:Schema(
        description = "폴더 이름. 앞뒤 공백을 지운 뒤 1-20자. 이모지·결합 문자는 1자로 센다. 같은 이름의 폴더를 여러 개 만들 수 있다",
        example = "겨울 아우터",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val name: String?,
) {
    fun toCreateCommand(userId: UUID): CreateFolderCommand = CreateFolderCommand(userId = userId, name = FolderName.of(name))

    fun toRenameCommand(
        userId: UUID,
        folderId: Long,
    ): RenameFolderCommand = RenameFolderCommand(userId = userId, folderId = folderId, name = FolderName.of(name))
}

@Schema(description = "폴더 공개 여부 바꾸기 요청")
data class FolderVisibilityRequest(
    @field:NotNull(message = IS_PUBLIC_REQUIRED_MESSAGE)
    @field:Schema(
        description = "true 면 공개, false 면 비공개. 비공개 폴더는 다른 사람 프로필·탐색에 보이지 않는다",
        example = "false",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val isPublic: Boolean?,
) {
    // @NotNull 이 걸러 여기서는 isPublic 이 null 이 아니다
    fun toCommand(
        userId: UUID,
        folderId: Long,
    ): ChangeFolderVisibilityCommand =
        ChangeFolderVisibilityCommand(userId = userId, folderId = folderId, isPublic = requireNotNull(isPublic))

    companion object {
        const val IS_PUBLIC_REQUIRED_MESSAGE = "공개 여부를 선택해 주세요."
    }
}

@Schema(description = "폴더에 위시 넣기 요청")
data class FolderWishesRequest(
    @field:ArraySchema(
        arraySchema =
            Schema(
                description = "넣을 위시 id. 1-100개, 중복은 하나로 센다. 이미 폴더에 든 위시는 건너뛴다",
                example = "[101, 102, 103]",
                requiredMode = Schema.RequiredMode.REQUIRED,
            ),
    )
    val wishIds: List<Long>?,
) {
    fun toCommand(
        userId: UUID,
        folderId: Long,
    ): PutFolderWishesCommand =
        PutFolderWishesCommand(userId = userId, folderId = folderId, wishIds = FolderWishIds.of(wishIds))
}

@Schema(description = "다른 폴더로 위시 옮기기 요청")
data class FolderMoveRequest(
    @field:ArraySchema(
        arraySchema =
            Schema(
                description = "옮길 위시 id. 1-100개, 중복은 하나로 센다. 이 폴더에 든 위시만 옮긴다. all 과 함께 보내지 않는다",
                example = "[101, 102]",
            ),
    )
    val wishIds: List<Long>? = null,
    @field:Schema(description = "옮겨 갈 폴더 id. 이 폴더와 같으면 400", example = "15", requiredMode = Schema.RequiredMode.REQUIRED)
    val targetFolderId: Long?,
    @field:Schema(
        description = "true 면 이 폴더의 위시 전부를 옮긴다(폴더 편집의 전체 선택, 개수 제한 없음). wishIds 와 함께 보내지 않는다",
        example = "true",
        nullable = true,
    )
    val all: Boolean? = null,
) {
    fun toCommand(
        userId: UUID,
        folderId: Long,
    ): MoveFolderWishesCommand =
        MoveFolderWishesCommand(
            userId = userId,
            folderId = folderId,
            // 대상이 빠진 요청은 "그런 폴더 없음" 과 같게 다룬다
            targetFolderId = targetFolderId ?: throw FolderException.notFound(),
            selection = FolderWishSelection.of(all, wishIds),
        )
}
