package com.depromeet.piki.product.source

import com.depromeet.piki.product.domain.ProductLink
import jakarta.annotation.PostConstruct
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

// 출처 커머스몰 표시명(sourcePlatform)의 단일 결정 지점 (#766). 응답 시점에 URL 에서 유도한다 — items 에 저장하지
// 않으므로 백오피스 수정·신규 등록이 과거 item 에도 즉시 소급된다.
// 인터페이스/구현 분리는 DomainAccessPolicy 와 같은 구조 — 소비자의 단위 테스트가 DB 없이 대체할 수 있게 한다.
interface SourcePlatformResolver {
    // 이 링크의 출처 몰 표시명. 백오피스 등록과 기본 목록(도메인 최장 일치, 같은 도메인은 등록)이 우선하고, 없으면 host 에서 유도한 임시값
    // (SourcePlatformFallback). 링크가 없거나(이미지 등록 item) host 가 없으면 null — 유도할 재료 자체가 없다.
    fun resolve(link: ProductLink?): String?
}

// DB(source_platforms) 기반 구현. 백오피스가 배포 없이 표시명을 바꾼다(DbDomainAccessPolicy 와 같은 패턴):
// 판정은 잦으므로(위시 목록 항목마다) 매번 DB 를 치지 않고 메모리 캐시로 읽고, 백오피스 수정(afterCommit)과
// 주기 재적재가 reload() 로 캐시를 갱신한다. 매칭 규칙(서브도메인 포함 도메인 단위, 정규형)은
// ProductLink.matchesAnyDomain 단일 술어가 진다.
@Component
class DbSourcePlatformResolver(
    private val sourcePlatformRepository: SourcePlatformJpaRepository,
) : SourcePlatformResolver {
    // 불변 List 를 통째로 교체(@Volatile)한다 — reader(응답 조립 스레드)는 항상 옛/새 전체 중 하나만 본다.
    // 도메인 길이 내림차순 정렬 — 부모/서브도메인 등록이 겹치는 host 는 더 구체적인(긴) 도메인의 표시명이 이긴다.
    @Volatile
    private var platforms: List<SourcePlatformRule> = emptyList()

    @PostConstruct
    fun load() {
        platforms = rules(sourcePlatformRepository.findAll())
    }

    private fun rules(registered: List<SourcePlatformEntity>): List<SourcePlatformRule> =
        SourcePlatformRule.merge(
            registered.map { SourcePlatformRule(it.domain, it.displayName, it.isHosting) },
            SourcePlatformDefaults.all,
        )

    // 백오피스 수정 직후(afterCommit)와 주기 재적재가 함께 부른다. 주기 재적재는 다른 인스턴스에서 바뀐 등록을
    // 이 인스턴스가 따라잡는 유일한 경로다 (DbDomainAccessPolicy.reload 와 같은 이유·같은 stale 상한).
    @Scheduled(fixedDelay = RELOAD_INTERVAL_MS)
    fun reload() = load()

    override fun resolve(link: ProductLink?): String? {
        link ?: return null
        return resolve(link, platforms)
    }

    // 이 도메인의 백오피스 등록을 지우면 나갈 표시명. 상세 화면의 삭제 안내가 쓴다
    fun resolveWithoutRegistration(domain: String): String =
        resolve(ProductLink.parse("https://$domain"), rules(sourcePlatformRepository.findAll().filterNot { it.domain == domain }))

    private fun resolve(
        link: ProductLink,
        rules: List<SourcePlatformRule>,
    ): String = SourcePlatformRule.displayName(link, rules) ?: SourcePlatformFallback.of(link.normalizedHost())

    companion object {
        // stale 상한. 표시명 변경은 사람 손의 백오피스 조작이라 분 단위 전파면 충분하다.
        private const val RELOAD_INTERVAL_MS = 300_000L
    }
}

// 호스팅 도메인(imweb.me 등)은 가게마다 하위 주소를 쓴다. 공개 접미사 목록에 없는 호스팅사는 fallback 이 호스팅사
// 이름을 내므로, 등록 도메인 바로 아래 라벨을 가게 이름으로 쓴다(#1339).
internal class SourcePlatformRule(
    val domain: String,
    private val displayName: String,
    private val hosting: Boolean,
) {
    // matchesAnyDomain 이 Collection 을 받으므로 미리 감싸 판정마다 리스트를 재생성하지 않는다.
    val domains: List<String> = listOf(domain)

    fun displayNameFor(host: String): String {
        if (!hosting || host == domain) return displayName
        val shop = host.removeSuffix(".$domain").substringAfterLast('.')
        // www.imweb.me 는 가게가 아니라 호스팅사 자신의 페이지다
        return if (shop in OWN_SITE_LABELS) displayName else shop
    }

    companion object {
        private val OWN_SITE_LABELS = setOf("www", "m")

        // 길이 내림차순이라 등록과 기본 중 어느 쪽에 있든 더 구체적인 도메인이 이긴다
        fun merge(
            registered: List<SourcePlatformRule>,
            defaults: List<SourcePlatformDefault>,
        ): List<SourcePlatformRule> =
            (registered + defaults.notRegistered(registered.map { it.domain }.toSet()).map { SourcePlatformRule(it.domain, it.displayName, it.hosting) })
                .sortedByDescending { it.domain.length }

        fun displayName(
            link: ProductLink,
            rules: List<SourcePlatformRule>,
        ): String? = rules.firstOrNull { link.matchesAnyDomain(it.domains) }?.displayNameFor(link.normalizedHost())
    }
}
