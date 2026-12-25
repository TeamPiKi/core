package com.depromeet.piki.userreport.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.bind.Binder
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class UserReportPropertiesTest {
    // 키가 어긋나면 신고 알림이 오류 없이 skip 돼 운영에서야 드러난다
    @Test
    fun `배포 설정이 쓰는 admin 키로 값을 읽는다`() {
        val source =
            MapConfigurationPropertySource(
                mapOf(
                    "admin.environment" to "prod",
                    "admin.discord-report-webhook-url" to "https://discord.test/webhook",
                ),
            )

        val prefix = UserReportProperties::class.java.getAnnotation(ConfigurationProperties::class.java).prefix
        val properties = Binder(source).bind(prefix, UserReportProperties::class.java).get()

        assertEquals(
            UserReportProperties(environment = "prod", discordReportWebhookUrl = "https://discord.test/webhook"),
            properties,
        )
    }

    @Test
    fun `toString 은 웹훅 URL 원문을 노출하지 않고 set 여부만 표시한다`() {
        val rendered = UserReportProperties(discordReportWebhookUrl = "https://discord.test/secret-webhook").toString()

        assertFalse(rendered.contains("secret-webhook"), "웹훅 URL 원문이 toString 에 노출됨")
        assertContains(rendered, "discordReportWebhookUrl=<set>")
        assertContains(UserReportProperties().toString(), "discordReportWebhookUrl=<none>")
    }
}
