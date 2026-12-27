package com.depromeet.piki.support

import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.springframework.data.repository.Repository as SpringDataRepository
import org.springframework.stereotype.Repository as RepositoryBean

/**
 * repository 구조를 동결하는 메타 테스트.
 *
 * 쓰는 쪽은 `XxxRepository` 만 알고, `XxxRepositoryImpl` 이 Spring Data 의 `XxxJpaRepository` 나 JdbcTemplate 을 감싼다.
 */
class RepositoryStructureTest {
    /** Spring Data 인터페이스와 그것을 직접 쓰는 클래스. */
    private val directUses =
        mapOf(
            // dev 전용이라 지울 때 정리할 곳을 늘리지 않으려고 직접 쓴다
            "user.repository.UserJpaRepository" to setOf("user.controller.DevUserController"),
        )

    @Test
    fun `Spring Data 인터페이스 이름은 JpaRepository 로 끝난다`() {
        assertTrue(springDataRepositories.isNotEmpty(), "검사할 repository 를 하나도 찾지 못했다")
        assertEquals(emptyList(), springDataRepositories.map { it.shortName }.filterNot { it.endsWith("JpaRepository") })
    }

    @Test
    fun `Spring Data 인터페이스는 같은 패키지의 RepositoryImpl 만 쓴다`() {
        val actual =
            springDataRepositories
                .flatMap { repository ->
                    repository.directDependenciesToSelf
                        .map { it.originClass }
                        .filterNot { it.packageName == repository.packageName && it.shortName.endsWith("RepositoryImpl") }
                        .map { repository.shortName to it.shortName }
                }.filterNot { (repository, user) -> user == repository }
                .groupBy({ it.first }, { it.second })
                .mapValues { it.value.toSet() }

        assertEquals(directUses, actual, "XxxRepository 인터페이스를 거치게 바꾼다. 더는 직접 쓰지 않는 항목은 directUses 에서 지운다")
    }

    @Test
    fun `저장소 구현체는 RepositoryImpl 로 끝나고 같은 이름의 인터페이스를 구현한다`() {
        val actual =
            repositoryBeans
                .filterNot { bean ->
                    bean.shortName.endsWith("RepositoryImpl") &&
                        bean.rawInterfaces.any { it.shortName == bean.shortName.removeSuffix("Impl") }
                }.map { it.shortName }

        assertTrue(repositoryBeans.isNotEmpty(), "검사할 구현체를 하나도 찾지 못했다")
        assertEquals(emptyList(), actual, "XxxRepository 인터페이스와 XxxRepositoryImpl 로 나눈다")
    }

    @Test
    fun `저장소 구현체는 직접 주입받지 않는다`() {
        val injected =
            repositoryBeans
                .flatMap { bean -> bean.directDependenciesToSelf.map { it.originClass.shortName to bean.shortName } }
                .filterNot { (user, bean) -> user == bean }
                .distinct()

        assertEquals(emptyList(), injected, "구현체 대신 XxxRepository 인터페이스를 주입받는다")
    }

    @Test
    fun `SQL 을 직접 쓰는 클래스는 저장소 구현체다`() {
        val sqlUsers =
            classes.filter { type -> type.directDependenciesFromSelf.any { it.targetClass.packageName.startsWith(JDBC_PACKAGE) } }

        assertTrue(sqlUsers.isNotEmpty(), "검사할 클래스를 하나도 찾지 못했다")
        assertEquals(emptyList(), sqlUsers.map { it.shortName }.distinct() - repositoryBeans.map { it.shortName }.toSet())
    }

    companion object {
        private const val JDBC_PACKAGE = "org.springframework.jdbc.core"
        private const val BASE_PACKAGE = "com.depromeet.piki."

        // JUnit 은 테스트마다 인스턴스를 새로 만들어, 클래스 스캔을 한 번만 하려고 companion 에 둔다
        private val classes: JavaClasses by lazy {
            ClassFileImporter().withImportOption(ImportOption.DoNotIncludeTests()).importPackages("com.depromeet.piki")
        }

        private val springDataRepositories: List<JavaClass> by lazy {
            classes.filter { it.isInterface && it.isAssignableTo(SpringDataRepository::class.java) }
        }

        private val repositoryBeans: List<JavaClass> by lazy {
            classes.filter { it.isAnnotatedWith(RepositoryBean::class.java) || it.simpleName.endsWith("RepositoryImpl") }
        }

        private val JavaClass.shortName: String
            get() = name.removePrefix(BASE_PACKAGE).substringBefore('$')
    }
}
