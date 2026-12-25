package com.depromeet.piki.userreport.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * 신고 알림 설정. 배포 환경 변수를 그대로 쓰려고 백오피스와 같은 `admin` prefix 를 유지한다.
 *
 * @property environment 이 앱이 도는 환경(dev/prod). 보내는 이름과 버튼에 싣는다.
 * @property discordReportWebhookUrl 신고 알림을 게시할 Discord 웹훅 URL(#1291, 민감. URL 자체가 게시 권한).
 *   봇 토큰 대신 웹훅을 쓰는 이유는 보내는 이름을 메시지마다 지정할 수 있어서다(dev-신고알림 · prod-신고알림).
 *   비면 게시 skip(fail-safe)이고 신고 자체는 정상 접수된다.
 */
@ConfigurationProperties(prefix = "admin")
data class UserReportProperties(
    val environment: String = "",
    val discordReportWebhookUrl: String = "",
) {
    override fun toString(): String =
        "UserReportProperties(environment=$environment, " +
            "discordReportWebhookUrl=${if (discordReportWebhookUrl.isBlank()) "<none>" else "<set>"})"
}
