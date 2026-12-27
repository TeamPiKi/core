package com.depromeet.piki.folder.service.dto

// 한 사람의 공개 집계. 둘 다 공개 폴더 기준이다
data class PublicFolderCountsResult(
    val folderCount: Long,
    val wishCount: Long,
)
