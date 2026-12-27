package com.depromeet.piki.support

import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 서비스 입출력 이름을 동결하는 메타 테스트. service.dto 밖에 선언한 입출력은 잡지 못한다. */
class ServiceDtoNameTest {
    /** 아직 이름을 바꾸지 않은 입력. 메서드 인자를 묶을 때 함께 바꾸며 새로 늘리지 않는다. */
    private val pending =
        setOf(
            "tournament.service.dto.AddTournamentItemsFromWish",
            "tournament.service.dto.CreateTournament",
            "tournament.service.dto.RecordMatch",
        )

    @Test
    fun `서비스 입출력 이름은 Command 나 Query 나 Result 로 끝난다`() {
        val names =
            ClassFileImporter()
                .withImportOption(ImportOption.DoNotIncludeTests())
                .importPackages("com.depromeet.piki")
                .filter { it.packageName.endsWith(".service.dto") && !it.enclosingClass.isPresent }
                .map { it.name.removePrefix("com.depromeet.piki.") }
        val misnamed = names.filterNot { name -> SUFFIXES.any { name.endsWith(it) } }.toSet()

        assertTrue(names.isNotEmpty(), "검사할 입출력을 하나도 찾지 못했다")
        assertEquals(pending, misnamed, "쓰기 입력은 Command, 읽기 입력은 Query, 출력은 Result 로 끝낸다. 이미 바꾼 항목은 pending 에서 지운다")
    }

    companion object {
        private val SUFFIXES = listOf("Command", "Query", "Result")
    }
}
