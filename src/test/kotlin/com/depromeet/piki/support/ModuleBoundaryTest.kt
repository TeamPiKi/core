package com.depromeet.piki.support

import com.depromeet.piki.PikiApplication
import org.springframework.modulith.core.ApplicationModules
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * 모듈(최상위 패키지) 경계를 동결하는 메타 테스트.
 *
 * 문서 조립 클래스를 뺀 모듈 순환은 전부 막는다. 다른 모듈의 repository 를 직접 쓰던 곳은 아래 목록에 적고 새로 쓰는 것만 막는다.
 * Spring Modulith 의 `verify()` 는 다른 모듈의 하위 패키지를 쓰는 것까지 막아 쓰지 않는다.
 *
 * 바이트코드에 타입이 남지 않는 의존(SQL·JPQL 문자열, `const val`, value class)과, 다른 모듈의 엔티티로 자기 repository 를
 * 만드는 우회는 잡지 못한다.
 */
class ModuleBoundaryTest {
    /** 모듈이 직접 쓰는 다른 모듈의 repository. */
    private val foreignRepositories =
        mapOf(
            "admin" to
                setOf(
                    "announcement.repository.AnnouncementRepository",
                    "common.ratelimit.ItemQuotaSettingsJpaRepository",
                    "folder.repository.FolderRepository",
                    "notification.repository.NotificationTemplateJpaRepository",
                    "product.routing.DomainAccessPolicyJpaRepository",
                    "product.rule.CommonRuleDomainJpaRepository",
                    "product.rule.ExtractionRuleJpaRepository",
                    "product.rule.ExtractionRuleRevisionJpaRepository",
                    "product.rule.ExtractionRuleSourceRepository",
                    "product.service.remote.ExtractionIdentityJpaRepository",
                    "product.service.remote.ExtractionModelJpaRepository",
                    "product.source.SourcePlatformJpaRepository",
                    "user.repository.UserRepository",
                    "userreport.repository.UserReportRepository",
                    "wishlist.repository.WishRepository",
                ),
            "auth" to setOf("user.repository.UserDetailRepository", "user.repository.UserRepository"),
            "explore" to
                setOf(
                    "block.repository.UserBlockRepository",
                    "friendship.repository.FriendshipRepository",
                    "wishlist.repository.WishRepository",
                ),
            "folder" to setOf("wishlist.repository.WishRepository"),
            "friendship" to setOf("block.repository.UserBlockRepository"),
            "item" to setOf("product.rule.ExtractionRuleSourceRepository"),
            "notification" to
                setOf(
                    "item.repository.ItemSnapshotRepository",
                    "tournament.repository.TournamentItemRepository",
                    "tournament.repository.TournamentRepository",
                    "tournament.repository.TournamentUserRepository",
                    "user.repository.UserRepository",
                    "wishlist.repository.WishRepository",
                ),
            "profile" to
                setOf(
                    "block.repository.UserBlockRepository",
                    "folder.repository.FolderRepository",
                    "folder.repository.FolderWishRepository",
                    "friendship.repository.FriendshipRepository",
                    "wishlist.repository.WishRepository",
                ),
            "tournament" to
                setOf(
                    "item.repository.ItemRepository",
                    "user.repository.UserRepository",
                    "wishlist.repository.WishMemoRepository",
                    "wishlist.repository.WishRepository",
                ),
            "wishlist" to setOf("item.repository.ItemRepository", "item.repository.ItemSnapshotRepository"),
        )

    @Test
    fun `모듈 사이에 순환이 없다`() {
        val cycle = shortestCycle(dependencies)

        assertTrue(dependencies.isNotEmpty(), "검사할 의존을 하나도 찾지 못했다")
        if (cycle.isNotEmpty()) {
            fail(
                "모듈 순환이 생겼다. 아래에서 이번에 추가한 의존을 찾아, 부르는 쪽 모듈의 인터페이스나 이벤트로 방향을 뒤집는다:\n" +
                    cycle.joinToString("\n") { (from, to) -> "$from -> $to: ${sourcesOf(from, to)}" },
            )
        }
    }

    @Test
    fun `다른 모듈의 repository 는 허용 목록에 있는 것만 직접 쓴다`() {
        val added = actualForeignRepositories - foreignRepositories.pairs()

        if (added.isNotEmpty()) {
            fail(
                "다른 모듈의 repository 를 직접 쓴다. 그 모듈의 서비스나 조회용 클래스를 거친다:\n" +
                    added.joinToString("\n") { (module, repository) ->
                        val sources = dependencies.filter { it.sourceModule == module && it.target == repository }.map { it.source }
                        "$module -> $repository: ${sources.distinct()}"
                    },
            )
        }
    }

    @Test
    fun `repository 허용 목록에는 지금도 쓰는 것만 남는다`() {
        val unused = foreignRepositories.pairs() - actualForeignRepositories

        if (unused.isNotEmpty()) fail("더는 쓰지 않는 항목을 foreignRepositories 에서 지운다: $unused")
    }

    @Test
    fun `다른 모듈이 구현하는 서비스 인터페이스는 Port 로 끝나고 구현체는 Adapter 로 끝난다`() {
        val misnamed =
            portImplementations.filterNot { (port, adapter) -> port.endsWith("Port") && adapter.endsWith("Adapter") }

        assertTrue(portImplementations.isNotEmpty(), "검사할 구현체를 하나도 찾지 못했다")
        if (misnamed.isNotEmpty()) {
            fail(
                "인터페이스는 Port, 구현체는 Adapter 로 끝나게 이름을 바꾼다:\n" +
                    misnamed.joinToString("\n") { (port, adapter) -> "$adapter : $port" },
            )
        }
    }

    private val actualForeignRepositories: Set<Pair<String, String>>
        get() = dependencies.filter { it.target.endsWith("Repository") }.map { it.sourceModule to it.target }.toSet()

    private fun Map<String, Set<String>>.pairs(): Set<Pair<String, String>> =
        flatMap { (key, values) -> values.map { key to it } }.toSet()

    private fun sourcesOf(
        from: String,
        to: String,
    ): List<String> =
        dependencies.filter { it.sourceModule == from && it.targetModule == to }.map { it.source }.distinct()

    private fun shortestCycle(edges: List<ModuleDependency>): List<Pair<String, String>> {
        val targets = edges.groupBy({ it.sourceModule }, { it.targetModule }).mapValues { it.value.toSet() }
        return targets.keys.mapNotNull { shortestCycleThrough(it, targets) }.minByOrNull { it.size }.orEmpty()
    }

    private fun shortestCycleThrough(
        module: String,
        targets: Map<String, Set<String>>,
    ): List<Pair<String, String>>? {
        val visited = mutableSetOf<String>()
        val paths = ArrayDeque(targets[module].orEmpty().map { listOf(module to it) })
        while (paths.isNotEmpty()) {
            val path = paths.removeFirst()
            val current = path.last().second
            if (current == module) return path
            if (visited.add(current)) targets[current].orEmpty().forEach { paths.add(path + (current to it)) }
        }
        return null
    }

    private data class ModuleDependency(
        val sourceModule: String,
        val source: String,
        val targetModule: String,
        val target: String,
    )

    companion object {
        private const val BASE_PACKAGE = "com.depromeet.piki."

        // 여러 모듈의 에러 코드를 모으는 문서 조립 지점이라 모듈 의존으로 치지 않는다. *ApiExamples 도 같다
        private val crossModuleCatalogs = setOf("common.openapi.ErrorCodeRegistry")

        // JUnit 은 테스트마다 인스턴스를 새로 만들어, 클래스 스캔을 한 번만 하려고 companion 에 둔다
        private val modules: ApplicationModules by lazy { ApplicationModules.of(PikiApplication::class.java) }

        private val dependencies: List<ModuleDependency> by lazy {
            modules
                .flatMap { module ->
                    module
                        .getDirectDependencies(modules)
                        .stream()
                        .toList()
                        // 상속받은 인터페이스의 의존은 그 인터페이스를 가진 모듈의 것이다
                        .filter { module.contains(it.sourceType) }
                        .map {
                            ModuleDependency(
                                sourceModule = module.identifier.toString(),
                                source = topLevelName(it.sourceType.name),
                                targetModule = it.targetModule.identifier.toString(),
                                target = topLevelName(it.targetType.name),
                            )
                        }
                }.filterNot { it.source in crossModuleCatalogs || it.source.endsWith("ApiExamples") }
                .distinct()
        }

        /** 다른 모듈의 service 패키지에 있는 인터페이스와 그 구현체. 응답 DTO 표시용 인터페이스는 service 에 없어 빠진다. */
        private val portImplementations: List<Pair<String, String>> by lazy {
            modules.flatMap { module ->
                module.basePackage.flatMap { type ->
                    type.rawInterfaces
                        .filter { it.packageName.startsWith(BASE_PACKAGE) && "service" in it.packageName.split('.') }
                        .filterNot { module.contains(it) }
                        .map { it.name.removePrefix(BASE_PACKAGE) to type.name.removePrefix(BASE_PACKAGE) }
                }
            }
        }

        private fun topLevelName(className: String): String = className.removePrefix(BASE_PACKAGE).substringBefore('$')
    }
}
