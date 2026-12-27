package com.depromeet.piki.support

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/** 도메인 예외와 에러 코드의 위치를 모듈의 domain 패키지로 동결하는 메타 테스트. 최상위 선언을 이름으로 찾아, 중첩 선언과 이름이 접미사 규칙을 벗어난 선언은 잡지 못한다. */
class DomainExceptionLocationTest {
    /** 외부 연동 실패를 나타내는 예외는 연동 코드 옆에 둔다. */
    private val integrationPackages = listOf("auth/infrastructure/", "product/service/remote/")

    @Test
    fun `도메인 예외와 에러 코드는 모듈의 domain 패키지에 둔다`() {
        val declarations =
            sourceRoot
                .walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .map { it.relativeTo(sourceRoot).invariantSeparatorsPath to it.readText() }
                .filterNot { (path, _) -> path.startsWith("common/") || integrationPackages.any { path.startsWith(it) } }
                .flatMap { (path, source) -> DECLARATION.findAll(source).map { path to it.groupValues[1] } }
                .toList()
        val misplaced = declarations.filterNot { (path, _) -> "domain" in path.split('/').drop(1).dropLast(1) }

        assertTrue(declarations.isNotEmpty(), "검사할 예외를 하나도 찾지 못했다")
        if (misplaced.isNotEmpty()) {
            fail(
                "모듈의 domain 패키지로 옮긴다. 외부 연동 예외라면 integrationPackages 에 그 패키지를 적는다:\n" +
                    misplaced.joinToString("\n") { (path, name) -> "$name: $path" },
            )
        }
    }

    companion object {
        private val sourceRoot = File("src/main/kotlin/com/depromeet/piki")
        private val DECLARATION = Regex("""^(?:@\S+ )*(?:\w+ )*(?:class|object|interface) (\w+(?:Exception|ErrorCode))\b""", RegexOption.MULTILINE)
    }
}
