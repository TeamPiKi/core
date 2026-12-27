package com.depromeet.piki.support

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** 서비스 입출력 이름을 동결하는 메타 테스트. service.dto 밖에 선언한 입출력은 잡지 못한다. */
class ServiceDtoNameTest {
    @Test
    fun `서비스 입출력 이름은 Command 나 Query 나 Result 로 끝난다`() {
        val names =
            MainClasses.all
                .filter { it.packageName.endsWith(".service.dto") && !it.enclosingClass.isPresent }
                .map { MainClasses.shortName(it) }
        val misnamed = names.filterNot { name -> SUFFIXES.any { name.endsWith(it) } }.toSet()

        assertTrue(names.isNotEmpty(), "검사할 입출력을 하나도 찾지 못했다")
        assertEquals(emptySet(), misnamed, "쓰기 입력은 Command, 읽기 입력은 Query, 출력은 Result 로 끝낸다")
    }

    companion object {
        private val SUFFIXES = listOf("Command", "Query", "Result")
    }
}
