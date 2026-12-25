package com.depromeet.piki.metrics.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.bind.Binder
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class MetricsReportPropertiesTest {
    // 키가 어긋나면 리포트가 오류 없이 skip 돼 운영에서야 드러난다
    @Test
    fun `배포 설정이 쓰는 admin 키로 값을 읽는다`() {
        val source =
            MapConfigurationPropertySource(
                mapOf(
                    "admin.environment" to "prod",
                    "admin.discord-bot-token" to "bot-token",
                    "admin.discord-metrics-channel-id" to "metrics-channel",
                    "admin.user-milestone-interval" to "500",
                ),
            )

        val prefix = MetricsReportProperties::class.java.getAnnotation(ConfigurationProperties::class.java).prefix
        val properties = Binder(source).bind(prefix, MetricsReportProperties::class.java).get()

        assertEquals(
            MetricsReportProperties(
                environment = "prod",
                discordBotToken = "bot-token",
                discordMetricsChannelId = "metrics-channel",
                userMilestoneInterval = 500,
            ),
            properties,
        )
    }

    @Test
    fun `toString 은 봇 토큰 원문을 노출하지 않고 set 여부만 표시한다`() {
        val rendered = MetricsReportProperties(discordBotToken = "super-secret-bot-token-value").toString()

        assertFalse(rendered.contains("super-secret-bot-token-value"), "봇 토큰 원문이 toString 에 노출됨")
        assertContains(rendered, "discordBotToken=<set>")
        assertContains(MetricsReportProperties().toString(), "discordBotToken=<none>")
    }
}
