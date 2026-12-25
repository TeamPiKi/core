package com.depromeet.piki.admin.extraction

import com.depromeet.piki.admin.config.AdminProperties
import com.depromeet.piki.common.config.ConditionalOnAdminEnabled
import com.depromeet.piki.metrics.report.DiscordMessageSender
import org.springframework.stereotype.Component

// 저장은 사람이 되돌릴 수 있어야 하고 거절은 사람이 관리 화면에서 이어받아야 해서, 둘 다 백오피스를 여는 채널에 알린다
@Component
@ConditionalOnAdminEnabled
class OpsBotNotifier(
    private val sender: DiscordMessageSender,
    private val adminProperties: AdminProperties,
) {
    fun applied(
        proposal: OriginalPriceSourceProposal,
        ruleId: Long,
    ) {
        post("정가 자리 자동 반영", COLOR_APPLIED, listOfNotNull("규칙 #$ruleId", proposal.host?.let(::code)) + bodyOf(proposal))
    }

    fun rejected(
        proposal: OriginalPriceSourceProposal,
        outcome: AutoApplyOutcome.Rejected,
    ) {
        val target = proposal.ruleId?.let { "규칙 #$it" } ?: "새 규칙 ${code(proposal.host.orEmpty())}"
        val reason = "사유: ${outcome.reason.description} (${outcome.reason})"
        val detail = outcome.detail.takeIf { it.isNotBlank() }?.let(::code)
        post("정가 자리 자동 반영 거절", COLOR_REJECTED, listOfNotNull(target, reason, detail) + bodyOf(proposal))
    }

    // 봇이 사람 몫으로 남긴 ops 이슈. 주소는 번호로 여기서 만든다. 봇이 쓴 주소를 그대로 실으면 채널에 임의 링크가 올라간다
    fun humanCheck(
        issueNumber: Int,
        summary: String,
    ): Boolean = post("사람 확인 필요", COLOR_REJECTED, listOf(code(summary), OPS_ISSUE_URL + issueNumber))

    private fun bodyOf(proposal: OriginalPriceSourceProposal): List<String> =
        listOf("```json\n${plain(proposal.source).take(SOURCE_MAX_LENGTH)}\n```") +
            proposal.evidence.take(EVIDENCE_SHOWN).map { "${code(it.url)} 정가 ${it.originalPrice}" }

    // 봇과 몰이 쓴 문자열은 코드 표시에 넣는다. 그대로 실으면 멘션과 링크로 렌더된다
    private fun code(text: String): String = "`${plain(text).take(TEXT_MAX_LENGTH)}`"

    private fun plain(text: String): String = text.replace("`", "'")

    private fun post(
        title: String,
        color: Int,
        lines: List<String>,
    ): Boolean {
        val channelId = adminProperties.discordAdminChannelId.ifBlank { return false }
        return sender.send(channelId, listOf(mapOf("title" to "[${adminProperties.environment}] $title", "description" to lines.joinToString("\n"), "color" to color)))
    }

    companion object {
        private const val COLOR_APPLIED = 0x2ECC71
        private const val COLOR_REJECTED = 0xE67E22
        private const val TEXT_MAX_LENGTH = 400
        private const val SOURCE_MAX_LENGTH = 1_200
        private const val EVIDENCE_SHOWN = 2
        private const val OPS_ISSUE_URL = "https://github.com/TeamPiKi/ops/issues/"
    }
}
