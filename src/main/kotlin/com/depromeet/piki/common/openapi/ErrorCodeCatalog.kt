package com.depromeet.piki.common.openapi

import com.depromeet.piki.announcement.domain.AnnouncementErrorCode
import com.depromeet.piki.auth.exception.AuthErrorCode
import com.depromeet.piki.auth.infrastructure.oauth.OAuthErrorCode
import com.depromeet.piki.auth.infrastructure.oauth.apple.AppleErrorCode
import com.depromeet.piki.common.exception.CommonErrorCode
import com.depromeet.piki.common.exception.ErrorCode
import com.depromeet.piki.common.storage.ImageStorageErrorCode
import com.depromeet.piki.explore.domain.ExploreErrorCode
import com.depromeet.piki.folder.domain.FolderErrorCode
import com.depromeet.piki.giveaway.domain.GiveawayErrorCode
import com.depromeet.piki.image.domain.ImageUploadErrorCode
import com.depromeet.piki.image.domain.ProductImageErrorCode
import com.depromeet.piki.item.domain.ItemErrorCode
import com.depromeet.piki.notification.domain.NotificationErrorCode
import com.depromeet.piki.product.domain.ProductLinkErrorCode
import com.depromeet.piki.tournament.service.TournamentErrorCode
import com.depromeet.piki.user.domain.UserErrorCode
import com.depromeet.piki.wishlist.domain.WishErrorCode
import org.springdoc.core.customizers.OpenApiCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

// 등록된 모든 ErrorCode 의 단일 집계점. 도메인이 code 를 이관하면 자기 enum 의 entries 를 여기 한 줄 더한다.
// (config/openapi 층이라 도메인 enum 을 참조해도 된다 — 문서 조립은 합성 지점의 관심사다.)
// 유니크·형식·번호안정은 ErrorCodeCatalogTest 가 이 목록을 기계 검증한다.
object ErrorCodeRegistry {
    val all: List<ErrorCode> =
        buildList {
            addAll(CommonErrorCode.entries)
            addAll(UserErrorCode.entries)
            addAll(AuthErrorCode.entries)
            addAll(OAuthErrorCode.entries)
            addAll(AppleErrorCode.entries)
            addAll(NotificationErrorCode.entries)
            addAll(AnnouncementErrorCode.entries)
            addAll(TournamentErrorCode.entries)
            addAll(WishErrorCode.entries)
            addAll(FolderErrorCode.entries)
            addAll(ExploreErrorCode.entries)
            addAll(ItemErrorCode.entries)
            addAll(ProductLinkErrorCode.entries)
            // PROXY-001~003(이미지 프록시)은 엔드포인트째 제거되어 빠졌다. prefix PROXY 는 재사용하지 않는다.
            // DELETE_FAILED 만 제외한다 — 호출부가 전부 runCatching 으로 삼켜 응답에 실릴 수 없다
            // (해당 enum 주석 참고). enum 단위 addAll 에서 유일하게 벗어나는 자리라 이유를 여기 남긴다.
            addAll(ImageStorageErrorCode.entries.filter { it != ImageStorageErrorCode.DELETE_FAILED })
            addAll(ImageUploadErrorCode.entries)
            addAll(ProductImageErrorCode.entries)
            addAll(GiveawayErrorCode.entries)
            // AnnouncementImageErrorCode 는 어드민 SSR 전용이라 의도적으로 미등록(해당 enum 주석 참고).
            // ProductSnapshotErrorCode·ProductExtractorErrorCode 도 비동기 파싱 워커 전용이라 같은 이유로 미등록.
            // 도메인 이관 시 여기에 addAll(XxxErrorCode.entries) 추가

        }
}

// 전체 code 사전(겹2). Swagger 상단 info.description 에 한 번만 주입되는 중앙 레퍼런스라 엔드포인트별 노이즈가 없다.
// prefix(=예외 클래스)별로 그룹핑하고 code·HTTP·의미 3열로 최소화한다. code 를 추가하면 표에 자동 등장한다(수기 아님).
fun errorCodeCatalogMarkdown(codes: List<ErrorCode>): String {
    val sections =
        codes
            .sortedBy { it.code }
            .groupBy { it.code.substringBefore("-") }
            .entries
            .joinToString("\n") { (prefix, group) ->
                val rows =
                    group.joinToString("\n") { "| ${it.code} | ${it.category.httpStatus.value()} | ${it.message} |" }
                "\n### $prefix\n\n| code | HTTP | 의미 |\n|---|---|---|\n$rows"
            }
    return "## 에러 코드\n\n실패 응답의 `code` 값 사전입니다. 성공 응답의 `code` 는 null 입니다.\n$sections"
}

@Configuration
class ErrorCodeCatalogConfig {
    // 문서 빌드 후 info.description 끝에 코드 카탈로그를 붙인다(기존 서술 뒤에 append).
    @Bean
    fun errorCodeCatalog(): OpenApiCustomizer =
        OpenApiCustomizer { openApi ->
            val info = openApi.info ?: return@OpenApiCustomizer
            info.description = (info.description ?: "") + "\n\n" + errorCodeCatalogMarkdown(ErrorCodeRegistry.all)
        }
}
