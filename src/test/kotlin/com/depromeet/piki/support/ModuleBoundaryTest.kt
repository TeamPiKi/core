package com.depromeet.piki.support

import com.depromeet.piki.PikiApplication
import org.springframework.modulith.core.ApplicationModules
import kotlin.test.Test
import kotlin.test.fail

/**
 * 모듈(최상위 패키지) 경계를 동결하는 메타 테스트.
 *
 * Spring Modulith 의 `verify()` 는 이미 있던 위반까지 전부 막아 쓰지 않는다. 있던 위반은 아래 두 목록에 적고 새 위반만 막는다.
 * 순환 목록이 비면 `verify()` 전환을 검토한다.
 *
 * 바이트코드에 타입이 남지 않는 의존(SQL·JPQL 문자열, `const val`, value class)과, 다른 모듈의 엔티티로 자기 repository 를
 * 만드는 우회는 잡지 못한다.
 */
class ModuleBoundaryTest {
    /** 순환을 만드는 방향으로 다른 모듈에 의존하는 클래스와 그 모듈. */
    private val cyclicDependencies =
        mapOf(
            "auth.service.AppleNotificationService" to setOf("notification"),
            "auth.service.AuthService" to setOf("notification"),
            "auth.service.GuestPlayTakeover" to setOf("tournament"),
            "friendship.controller.dto.FriendResponse" to setOf("profile"),
            "friendship.service.FriendshipService" to setOf("block", "profile"),
            "friendship.service.dto.FriendSummary" to setOf("profile"),
            "metrics.dashboard.MetricsController" to setOf("admin"),
            "metrics.milestone.UserMilestoneAnnouncer" to setOf("admin"),
            "metrics.milestone.UserMilestoneListener" to setOf("admin"),
            "metrics.report.HttpDiscordMessageSender" to setOf("admin"),
            "metrics.report.WeeklyReportScheduler" to setOf("admin"),
            "metrics.report.WeeklyReportService" to setOf("admin"),
            "user.controller.DevUserApi" to setOf("auth"),
            "user.controller.DevUserController" to setOf("auth"),
            "user.service.WithdrawalPersistenceService" to
                setOf(
                    "block",
                    "folder",
                    "friendship",
                    "giveaway",
                    "notification",
                    "wishlist",
                ),
            "user.service.WithdrawalService" to setOf("auth", "giveaway", "notification"),
            "userreport.service.DiscordReportNotifier" to setOf("admin"),
            "wishlist.service.WishlistService" to setOf("tournament"),
        )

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
            "auth" to
                setOf(
                    "tournament.repository.TournamentItemRepository",
                    "tournament.repository.TournamentRepository",
                    "tournament.repository.TournamentUserRepository",
                    "user.repository.UserDetailRepository",
                    "user.repository.UserRepository",
                ),
            "block" to setOf("friendship.repository.FriendshipRepository"),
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
            "user" to
                setOf(
                    "block.repository.UserBlockRepository",
                    "folder.repository.FolderRepository",
                    "folder.repository.FolderWishRepository",
                    "friendship.repository.FriendshipRepository",
                    "giveaway.repository.GiveawayEntryRepository",
                    "notification.fcm.repository.UserDeviceRepository",
                    "notification.repository.NotificationRepository",
                    "wishlist.repository.WishMemoRepository",
                    "wishlist.repository.WishRepository",
                ),
            "wishlist" to setOf("item.repository.ItemRepository", "item.repository.ItemSnapshotRepository"),
        )

    @Test
    fun `허용 목록에 없는 의존은 모듈 순환을 만들지 않는다`() {
        val cycle = shortestCycle(dependenciesOutsideAllowlist)

        if (cycle.isNotEmpty()) {
            fail(
                "모듈 순환이 생겼다. 아래에서 이번에 추가한 의존을 찾아, 부르는 쪽 모듈의 인터페이스나 이벤트로 방향을 뒤집는다:\n" +
                    cycle.joinToString("\n") { (from, to) -> "$from -> $to: ${sourcesOf(from, to)}" },
            )
        }
    }

    @Test
    fun `순환 허용 목록에는 지금도 순환을 만드는 의존만 남는다`() {
        // 풀린 항목을 되돌려 놓고 다음 항목을 판정한다. 따로 판정하면 둘이 함께 만드는 순환을 둘 다 풀린 것으로 본다
        val remaining = dependenciesOutsideAllowlist.toMutableList()
        val resolved =
            cyclicDependencies.pairs().filter { (source, module) ->
                val allowed = dependencies.filter { it.source == source && it.targetModule == module }
                val cyclic = allowed.isNotEmpty() && shortestPath(remaining, module, source.substringBefore('.')).isNotEmpty()
                if (!cyclic) remaining += allowed
                !cyclic
            }

        if (resolved.isNotEmpty()) fail("의존이 사라졌거나 순환이 풀린 항목을 cyclicDependencies 에서 지운다: $resolved")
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

    private val dependenciesOutsideAllowlist: List<ModuleDependency>
        get() = dependencies.filterNot { it.targetModule in cyclicDependencies[it.source].orEmpty() }

    private val actualForeignRepositories: Set<Pair<String, String>>
        get() = dependencies.filter { it.target.endsWith("Repository") }.map { it.sourceModule to it.target }.toSet()

    private fun Map<String, Set<String>>.pairs(): Set<Pair<String, String>> =
        flatMap { (key, values) -> values.map { key to it } }.toSet()

    private fun sourcesOf(
        from: String,
        to: String,
    ): List<String> =
        dependenciesOutsideAllowlist.filter { it.sourceModule == from && it.targetModule == to }.map { it.source }.distinct()

    private fun shortestCycle(edges: List<ModuleDependency>): List<Pair<String, String>> =
        edges
            .map { it.sourceModule }
            .distinct()
            .map { shortestPath(edges, it, it) }
            .filter { it.isNotEmpty() }
            .minByOrNull { it.size }
            .orEmpty()

    // from 과 to 가 같으면 그 모듈을 지나는 순환이다
    private fun shortestPath(
        edges: List<ModuleDependency>,
        from: String,
        to: String,
    ): List<Pair<String, String>> {
        val targets = edges.groupBy({ it.sourceModule }, { it.targetModule }).mapValues { it.value.toSet() }
        val visited = mutableSetOf<String>()
        val paths = ArrayDeque(targets[from].orEmpty().map { listOf(from to it) })
        while (paths.isNotEmpty()) {
            val path = paths.removeFirst()
            val current = path.last().second
            if (current == to) return path
            if (visited.add(current)) targets[current].orEmpty().forEach { paths.add(path + (current to it)) }
        }
        return emptyList()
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
        private val dependencies: List<ModuleDependency> by lazy {
            val modules = ApplicationModules.of(PikiApplication::class.java)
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

        private fun topLevelName(className: String): String = className.removePrefix(BASE_PACKAGE).substringBefore('$')
    }
}
