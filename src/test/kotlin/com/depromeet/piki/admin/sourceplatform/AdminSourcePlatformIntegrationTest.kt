package com.depromeet.piki.admin.sourceplatform

import com.depromeet.piki.product.domain.ProductLink
import com.depromeet.piki.product.source.DbSourcePlatformResolver
import com.depromeet.piki.product.source.SourcePlatformDefaults
import com.depromeet.piki.product.source.SourcePlatformEntity
import com.depromeet.piki.product.source.SourcePlatformJpaRepository
import com.depromeet.piki.support.IntegrationTestSupport
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import java.util.UUID
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// 백오피스 출처 몰 표시명 화면(목록 · 상세)의 시나리오·렌더 contract (#766).
// @Transactional 자동 롤백을 쓰지 않는다 — 저장·삭제가 afterCommit 에 캐시 reload 를 걸고(롤백되면 타지 않는다),
// 표시명 캐시(@Volatile)는 롤백으로 되돌아가지 않아 다른 테스트로 누수된다. 각 테스트가 자기 행을 정리하고 reload 한다.
// 단언에 한글을 쓰지 않는다 — 렌더된 HTML 을 문자열로 훑으므로 응답 charset 에 결과가 좌우되지 않게 ASCII 로 고정한다.
class AdminSourcePlatformIntegrationTest : IntegrationTestSupport() {
    @Autowired
    private lateinit var webApplicationContext: WebApplicationContext

    @Autowired
    private lateinit var sourcePlatformRepository: SourcePlatformJpaRepository

    @Autowired
    private lateinit var sourcePlatformResolver: DbSourcePlatformResolver

    @Autowired
    private lateinit var adminSourcePlatformService: AdminSourcePlatformService

    private fun mockMvc(): MockMvc =
        MockMvcBuilders
            .webAppContextSetup(webApplicationContext)
            .apply<DefaultMockMvcBuilder>(springSecurity())
            .build()

    private fun html(
        mockMvc: MockMvc,
        url: String,
    ): String =
        mockMvc
            .perform(get(url))
            .andExpect(status().isOk)
            .andReturn()
            .response.contentAsString

    @Test
    fun `추가 폼은 대문자·trailing dot 입력을 정규형으로 저장하고 서브도메인 포함으로 즉시 반영한다`() {
        val mockMvc = mockMvc()
        val suffix = UUID.randomUUID()
        val domain = "added-$suffix.example.com"
        val displayName = "MALL-$suffix"
        try {
            mockMvc
                .perform(
                    post("/admin/source-platforms")
                        .with(csrf())
                        .param("domain", "ADDED-${suffix.toString().uppercase()}.EXAMPLE.COM.")
                        .param("displayName", displayName),
                ).andExpect(status().is3xxRedirection)
                .andExpect(redirectedUrl("/admin/source-platforms?updated"))

            val saved = sourcePlatformRepository.findById(domain).orElseThrow()
            assertEquals(displayName, saved.displayName)
            // afterCommit reload 로 배포 없이 곧바로 판정에 반영되고, 서브도메인 host 도 도메인 단위 매칭으로 잡힌다.
            assertEquals(displayName, sourcePlatformResolver.resolve(ProductLink.parse("https://shop.$domain/p")))

            val board = html(mockMvc, "/admin/source-platforms")
            assertContains(board, domain)
            assertContains(board, displayName)
        } finally {
            sourcePlatformRepository.findById(domain).ifPresent { sourcePlatformRepository.delete(it) }
            sourcePlatformResolver.reload()
        }
    }

    @Test
    fun `추가 폼은 URL host 로 해석될 수 없는 도메인을 거부한다`() {
        // 쿼리 문자·빈 라벨이 든 문자열은 저장돼도 어떤 URL host 와도 매칭되지 않는 유령 행이 된다 —
        // 운영 화면에선 성공으로 보이므로 저장 전에 거른다. SSR 이라 400 대신 에러를 표시한 목록 화면(200)으로 돌아온다.
        val mockMvc = mockMvc()
        // raw 키 조회만으로는 정규화된 다른 키로 저장되는 경우를 못 잡는다 — 총량 불변으로 "어떤 키로도 저장 없음"을 고정한다.
        val beforeCount = sourcePlatformRepository.count()
        listOf("example.com?preview=1", "foo..example.com").forEach { raw ->
            mockMvc
                .perform(
                    post("/admin/source-platforms")
                        .with(csrf())
                        .param("domain", raw)
                        .param("displayName", "GHOST"),
                ).andExpect(status().isOk)
            assertTrue(sourcePlatformRepository.findById(raw).isEmpty, "유령 도메인이 저장되면 안 된다: $raw")
        }
        assertEquals(beforeCount, sourcePlatformRepository.count(), "거부된 입력은 어떤 키로도 저장되면 안 된다")
    }

    @Test
    fun `겹치는 도메인 등록에서는 가장 구체적인 도메인의 표시명이 이긴다`() {
        // 부모/서브도메인 등록이 겹칠 때 길이 내림차순 정렬이 구체(긴) 쪽을 먼저 매칭시킨다 —
        // 정렬·매칭 구현이 바뀌어 부모가 먼저 잡히는 회귀를 여기서 잡는다.
        val parent = "parent-${UUID.randomUUID()}.example.com"
        val child = "shop.$parent"
        try {
            sourcePlatformRepository.save(SourcePlatformEntity(domain = parent, displayName = "PARENT"))
            sourcePlatformRepository.save(SourcePlatformEntity(domain = child, displayName = "CHILD"))
            sourcePlatformResolver.reload()

            assertEquals("CHILD", sourcePlatformResolver.resolve(ProductLink.parse("https://m.$child/item")))
            // 부모까지만 매칭되는 host 는 여전히 부모의 표시명이다.
            assertEquals("PARENT", sourcePlatformResolver.resolve(ProductLink.parse("https://$parent/item")))
        } finally {
            listOf(parent, child).forEach { d -> sourcePlatformRepository.findById(d).ifPresent { sourcePlatformRepository.delete(it) } }
            sourcePlatformResolver.reload()
        }
    }

    @Test
    fun `호스팅으로 등록한 도메인은 하위 주소마다 가게 이름을 내고 가게를 따로 등록하면 그 표시명이 이긴다`() {
        val mockMvc = mockMvc()
        val hosting = "hosting-${UUID.randomUUID()}.example.com"
        val registeredShop = "known.$hosting"
        try {
            mockMvc
                .perform(
                    post("/admin/source-platforms")
                        .with(csrf())
                        .param("domain", hosting)
                        .param("displayName", "HOSTING")
                        .param("hosting", "on"),
                ).andExpect(redirectedUrl("/admin/source-platforms?updated"))
            sourcePlatformRepository.save(SourcePlatformEntity(domain = registeredShop, displayName = "KNOWN-SHOP"))
            sourcePlatformResolver.reload()

            assertTrue(sourcePlatformRepository.findById(hosting).orElseThrow().isHosting)
            assertEquals("pedlar", sourcePlatformResolver.resolve(ProductLink.parse("https://pedlar.$hosting/p")))
            assertEquals("KNOWN-SHOP", sourcePlatformResolver.resolve(ProductLink.parse("https://$registeredShop/p")))
            assertEquals("HOSTING", sourcePlatformResolver.resolve(ProductLink.parse("https://$hosting/p")))

            // 상세는 저장된 값으로 체크된 채 열리므로 표시명만 고쳐도 호스팅이 유지된다
            assertContains(html(mockMvc, "/admin/source-platforms/$hosting"), "checked")
            mockMvc
                .perform(
                    post("/admin/source-platforms/$hosting").with(csrf()).param("displayName", "HOSTING").param("hosting", "on"),
                ).andExpect(redirectedUrl("/admin/source-platforms?updated"))
            assertEquals("pedlar", sourcePlatformResolver.resolve(ProductLink.parse("https://pedlar.$hosting/p")))

            // 체크를 빼고 저장하면 일반 도메인으로 돌아가 하위 주소도 등록한 표시명을 쓴다
            mockMvc
                .perform(post("/admin/source-platforms/$hosting").with(csrf()).param("displayName", "HOSTING"))
                .andExpect(redirectedUrl("/admin/source-platforms?updated"))
            assertEquals("HOSTING", sourcePlatformResolver.resolve(ProductLink.parse("https://pedlar.$hosting/p")))
        } finally {
            listOf(hosting, registeredShop).forEach { d -> sourcePlatformRepository.findById(d).ifPresent { sourcePlatformRepository.delete(it) } }
            sourcePlatformResolver.reload()
        }
    }

    @Test
    fun `기본 목록의 도메인은 등록 없이 표시명이 나가고 백오피스 등록이 덮었다가 지우면 기본으로 돌아간다`() {
        val mockMvc = mockMvc()
        val default = SourcePlatformDefaults.all.first { !it.hosting }
        val link = ProductLink.parse("https://www.${default.domain}/p")
        val override = "OVERRIDE-${UUID.randomUUID()}"
        try {
            assertEquals(default.displayName, sourcePlatformResolver.resolve(link))
            // 기본 항목은 고칠 대상이 아니라 상세 링크 없이 목록에만 보인다
            val board = html(mockMvc, "/admin/source-platforms")
            assertContains(board, default.domain)
            assertTrue(!board.contains("/admin/source-platforms/${default.domain}\""))

            mockMvc
                .perform(post("/admin/source-platforms").with(csrf()).param("domain", default.domain).param("displayName", override))
                .andExpect(redirectedUrl("/admin/source-platforms?updated"))
            assertEquals(override, sourcePlatformResolver.resolve(link))
            assertContains(html(mockMvc, "/admin/source-platforms"), "/admin/source-platforms/${default.domain}\"")
            assertEquals(default.displayName, adminSourcePlatformService.displayNameAfterDelete(default.domain))

            mockMvc
                .perform(post("/admin/source-platforms/${default.domain}/delete").with(csrf()))
                .andExpect(redirectedUrl("/admin/source-platforms?deleted"))
            assertEquals(default.displayName, sourcePlatformResolver.resolve(link))
        } finally {
            sourcePlatformRepository.findById(default.domain).ifPresent { sourcePlatformRepository.delete(it) }
            sourcePlatformResolver.reload()
        }
    }

    @Test
    fun `상세는 표시명을 교체하고 즉시 반영한다`() {
        val mockMvc = mockMvc()
        val domain = "detail-${UUID.randomUUID()}.example.com"
        val oldName = "OLD-${UUID.randomUUID()}"
        val newName = "NEW-${UUID.randomUUID()}"
        try {
            sourcePlatformRepository.save(SourcePlatformEntity(domain = domain, displayName = oldName))
            sourcePlatformResolver.reload()

            // 도메인에 점이 들어간 path variable 이 잘리지 않고 상세로 매핑된다.
            val detail = html(mockMvc, "/admin/source-platforms/$domain")
            assertContains(detail, domain)
            assertContains(detail, oldName)
            // 삭제 박스가 이 도메인의 실측 fallback 을 보여준다 — 모델 배선(fallbackName)이 빠지면 빈 태그로 조용히 회귀한다.
            assertContains(detail, "<b>example</b>")

            mockMvc
                .perform(
                    post("/admin/source-platforms/$domain")
                        .with(csrf())
                        .param("displayName", newName),
                ).andExpect(status().is3xxRedirection)
                .andExpect(redirectedUrl("/admin/source-platforms?updated"))

            assertEquals(newName, sourcePlatformRepository.findById(domain).orElseThrow().displayName)
            assertEquals(newName, sourcePlatformResolver.resolve(ProductLink.parse("https://$domain/p")))
        } finally {
            sourcePlatformRepository.findById(domain).ifPresent { sourcePlatformRepository.delete(it) }
            sourcePlatformResolver.reload()
        }
    }

    @Test
    fun `상세에서 삭제하면 URL 에서 유도한 임시 표시명으로 돌아간다`() {
        val mockMvc = mockMvc()
        val domain = "deleted-${UUID.randomUUID()}.example.com"
        try {
            sourcePlatformRepository.save(SourcePlatformEntity(domain = domain, displayName = "GONE"))
            sourcePlatformResolver.reload()

            mockMvc
                .perform(post("/admin/source-platforms/$domain/delete").with(csrf()))
                .andExpect(status().is3xxRedirection)
                .andExpect(redirectedUrl("/admin/source-platforms?deleted"))

            assertTrue(sourcePlatformRepository.findById(domain).isEmpty)
            // 등록 없음 = fallback. 삭제 즉시(afterCommit reload) 등록 가능 도메인의 첫 라벨로 유도된다.
            assertEquals("example", sourcePlatformResolver.resolve(ProductLink.parse("https://$domain/p")))
        } finally {
            sourcePlatformRepository.findById(domain).ifPresent { sourcePlatformRepository.delete(it) }
            sourcePlatformResolver.reload()
        }
    }

    @Test
    fun `등록이 없는 도메인의 상세는 목록으로 리다이렉트된다`() {
        // 다른 운영자가 방금 지웠거나 URL 을 손으로 친 경우 — 500 대신 목록으로 돌려보낸다.
        mockMvc()
            .perform(get("/admin/source-platforms/missing-${UUID.randomUUID()}.example.com"))
            .andExpect(status().is3xxRedirection)
            .andExpect(redirectedUrl("/admin/source-platforms?missing"))
    }
}
