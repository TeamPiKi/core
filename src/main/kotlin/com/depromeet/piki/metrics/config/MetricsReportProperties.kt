package com.depromeet.piki.metrics.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * 지표 리포트와 가입자 마일스톤 알림 설정. 배포 환경 변수를 그대로 쓰려고 백오피스와 같은 `admin` prefix 를 유지한다.
 *
 * @property environment 이 앱이 도는 환경(dev/prod). 주간 리포트 자동 발송을 prod 로 한정한다.
 * @property discordBotToken Discord Bot API 인증 토큰(민감). 비면 게시 skip.
 * @property discordMetricsChannelId 게시할 Discord 채널 id. 비면 게시 skip(fail-safe).
 * @property userMilestoneInterval 누적 가입자가 이 수의 배수를 넘을 때마다 알린다.
 */
@ConfigurationProperties(prefix = "admin")
data class MetricsReportProperties(
    val environment: String = "",
    val discordBotToken: String = "",
    val discordMetricsChannelId: String = "",
    val userMilestoneInterval: Long = 1000,
) {
    override fun toString(): String =
        "MetricsReportProperties(environment=$environment, " +
            "discordBotToken=${if (discordBotToken.isBlank()) "<none>" else "<set>"}, " +
            "discordMetricsChannelId=$discordMetricsChannelId, userMilestoneInterval=$userMilestoneInterval)"
}
