package com.depromeet.piki.support

import java.io.File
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
            SOURCE_ROOT
                .walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .map { it.relativeTo(SOURCE_ROOT).invariantSeparatorsPath.substringBeforeLast('/').replace('/', '.') to it.readText() }
                .filter { (packageName, _) -> packageName.endsWith(".service.dto") }
                .flatMap { (packageName, source) -> DECLARATION.findAll(source).map { "$packageName.${it.groupValues[1]}" } }
                .toList()
        val misnamed = names.filterNot { name -> SUFFIXES.any { name.endsWith(it) } }.toSet()

        assertTrue(names.isNotEmpty(), "검사할 입출력을 하나도 찾지 못했다")
        assertEquals(pending, misnamed, "쓰기 입력은 Command, 읽기 입력은 Query, 출력은 Result 로 끝낸다. 이미 바꾼 항목은 pending 에서 지운다")
    }

    companion object {
        private val SOURCE_ROOT = File("src/main/kotlin/com/depromeet/piki")

        // 줄 맨 앞의 선언만 본다. 묶음 안의 중첩 타입은 바깥 이름으로 역할이 드러난다
        private val DECLARATION = Regex("""^(?:@\S+ )*(?:\w+ )*(?:class|object|interface) (\w+)""", RegexOption.MULTILINE)
        private val SUFFIXES = listOf("Command", "Query", "Result")
    }
}
