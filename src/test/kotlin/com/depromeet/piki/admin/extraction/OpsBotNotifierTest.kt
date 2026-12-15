package com.depromeet.piki.admin.extraction

import com.depromeet.piki.admin.config.AdminProperties
import com.depromeet.piki.support.StubDiscordMessageSender
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OpsBotNotifierTest {
    private val sender = StubDiscordMessageSender()
    private val proposal =
        OriginalPriceSourceProposal(
            ruleId = 8,
            host = null,
            source = """{"css":{"selector":"del`@everyone`"}}""",
            evidence = listOf(PriceEvidence("https://zigzag.kr/catalog/products/2", 129_000)),
        )

    private fun notifier(channelId: String = "admin-channel") =
        OpsBotNotifier(sender, AdminProperties(discordAdminChannelId = channelId, environment = "prod"))

    @Test
    fun `반영을 백오피스를 여는 채널에 알리고 봇이 쓴 자리는 코드 블록 밖으로 나가지 못한다`() {
        notifier().applied(proposal, ruleId = 8)

        val sent = sender.sent.single()
        val description = sent.embeds.single()["description"] as String
        assertEquals("admin-channel", sent.channelId)
        assertEquals("[prod] 정가 자리 자동 반영", sent.embeds.single()["title"])
        assertTrue(description.startsWith("규칙 #8\n"))
        assertTrue(description.contains("del'@everyone'"))
        assertFalse(description.contains("del`"))
    }

    @Test
    fun `거절은 사유의 뜻과 code 를 함께 알린다`() {
        notifier().rejected(proposal, AutoApplyOutcome.Rejected(AutoApplyRejection.VALUE_MISMATCH, "읽은 정가 99000, 근거의 정가 129000"))

        val description = sender.sent.single().embeds.single()["description"] as String
        assertTrue(description.contains(AutoApplyRejection.VALUE_MISMATCH.description))
        assertTrue(description.contains("VALUE_MISMATCH"))
        assertTrue(description.contains("`읽은 정가 99000, 근거의 정가 129000`"))
    }

    @Test
    fun `채널을 적지 않은 환경에서는 보내지 않는다`() {
        notifier(channelId = "").applied(proposal, ruleId = 8)

        assertTrue(sender.sent.isEmpty())
    }

    @Test
    fun `사람 몫으로 남긴 이슈는 번호로 만든 주소와 함께 알린다`() {
        val posted = notifier().humanCheck(36, "무신사 차단 후보 1건 `@here`")

        val description = sender.sent.single().embeds.single()["description"] as String
        assertTrue(posted)
        assertTrue(description.endsWith("https://github.com/TeamPiKi/ops/issues/36"))
        assertTrue(description.contains("'@here'"))
    }

    @Test
    fun `host 와 거절 사유에 섞인 문자열도 링크나 멘션으로 읽히지 않게 코드 표시에 넣는다`() {
        val injected = proposal.copy(ruleId = null, host = "[열기](https://evil.example)")

        notifier().rejected(injected, AutoApplyOutcome.Rejected(AutoApplyRejection.PROBE_FAILED, "@everyone `x`"))

        val description = sender.sent.single().embeds.single()["description"] as String
        assertTrue(description.contains("새 규칙 `[열기](https://evil.example)`"))
        assertTrue(description.contains("`@everyone 'x'`"))
    }
}
