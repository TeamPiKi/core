package com.depromeet.piki.support

import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.domain.JavaMethod
import com.tngtech.archunit.core.domain.JavaModifier
import org.springframework.stereotype.Service
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 서비스 메서드의 인자 모양을 동결하는 메타 테스트.
 *
 * `@Service` 만 본다. pending 은 개수만 세므로 같은 서비스 안에서 하나를 묶고 하나를 늘리면 잡지 못한다.
 */
class ServiceArgumentTest {
    /** 아직 인자를 묶지 않은 서비스와 그 메서드 수. 묶으면서 줄이고 새로 늘리지 않는다. */
    private val pending =
        mapOf(
            "admin.access.AdminAllowlistService" to 3,
            "admin.announcement.AdminAnnouncementService" to 5,
            "admin.announcement.AnnouncementProgressWriter" to 3,
            "admin.announcement.AnnouncementSendService" to 1,
            "admin.announcement.AnnouncementWriter" to 2,
            "admin.audit.AdminAuditService" to 1,
            "admin.extraction.AdminCommonRuleDomainService" to 2,
            "admin.extraction.AdminExtractionIdentityService" to 1,
            "admin.extraction.AdminExtractionModelService" to 2,
            "admin.extraction.AdminExtractionPolicyService" to 2,
            "admin.extraction.AdminExtractionRuleService" to 4,
            "admin.extraction.ExtractionModelWriter" to 2,
            "admin.extraction.OriginalPriceSourceAutoApplyService" to 1,
            "admin.logging.AdminDebugLogService" to 1,
            "admin.quota.AdminItemQuotaService" to 2,
            "admin.quota.ItemQuotaSettingsWriter" to 2,
            "admin.sourceplatform.AdminSourcePlatformService" to 2,
            "admin.template.AdminTemplateService" to 2,
            "auth.service.AuthService" to 1,
            "auth.service.GuestPlayTakeover" to 1,
            "auth.service.OAuthLoginService" to 1,
            "auth.service.OAuthUrlService" to 1,
            "auth.service.SocialAccountService" to 1,
            "auth.service.SocialAccountWriter" to 2,
            "item.service.ItemParsingService" to 1,
            "item.service.UserInputRecorder" to 1,
            "metrics.dashboard.MetricsService" to 3,
            "notification.fcm.service.UserDeviceService" to 2,
            "notification.service.AnnouncementBroadcaster" to 1,
            "notification.service.NotificationService" to 3,
            "product.rule.ExtractionRuleStore" to 3,
            "tournament.service.TournamentInviteService" to 2,
            "tournament.service.TournamentItemPersistenceService" to 6,
            "tournament.service.TournamentItemService" to 5,
            "tournament.service.TournamentService" to 18,
            "tournament.service.TournamentSocialPersistenceService" to 2,
            "user.service.ProfileUpdateService" to 2,
            "user.service.UserService" to 4,
        )

    @Test
    fun `서비스 메서드는 값을 하나만 받는다`() {
        val services = MainClasses.all.filter { it.isAnnotatedWith(Service::class.java) }
        val actual =
            services
                .associate { service -> MainClasses.shortName(service) to service.methods.count { it.takesSeveralValues() } }
                .filterValues { it > 0 }

        assertTrue(services.isNotEmpty(), "검사할 서비스를 하나도 찾지 못했다")
        assertEquals(pending.toSortedMap(), actual.toSortedMap(), "값이 둘 이상이면 Command 나 Query 로 묶는다. 줄어든 만큼 pending 에서 뺀다")
    }

    // 기본 인자를 쓰면 Kotlin 이 name$default 를 따로 만들어 원래 메서드와 두 번 세게 된다
    private fun JavaMethod.takesSeveralValues(): Boolean =
        JavaModifier.PUBLIC in modifiers &&
            JavaModifier.SYNTHETIC !in modifiers &&
            rawParameterTypes.count { !it.isFunction() } > 1

    private fun JavaClass.isFunction(): Boolean = packageName == "kotlin.jvm.functions"
}
