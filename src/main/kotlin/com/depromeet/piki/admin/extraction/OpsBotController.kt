package com.depromeet.piki.admin.extraction

import com.depromeet.piki.admin.config.ClientIp
import com.depromeet.piki.common.config.ConditionalOnAdminEnabled
import io.swagger.v3.oas.annotations.Hidden
import jakarta.servlet.http.HttpServletRequest
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import tools.jackson.databind.JsonNode

// 운영 봇이 부르는 경로. 인증은 OpsBotAccessFilter 가 한다.
@Hidden
@RestController
@ConditionalOnAdminEnabled
@RequestMapping("/admin-access/ops")
class OpsBotController(
    private val autoApplyService: OriginalPriceSourceAutoApplyService,
    private val quota: OpsBotQuota,
    private val notifier: OpsBotNotifier,
) {
    // 봇이 사람 몫으로 남긴 이슈를 채널에 띄운다. Discord 토큰을 봇이 쓰는 저장소에 두지 않으려고 이 서버가 대신 보낸다
    @PostMapping("/notices")
    fun notice(
        @RequestBody request: OpsNoticeRequest,
    ): OpsNoticeResponse {
        val issue = request.issue?.takeIf { it > 0 } ?: return OpsNoticeResponse(false)
        if (!quota.tryConsume()) return OpsNoticeResponse(false)
        return OpsNoticeResponse(notifier.humanCheck(issue, request.summary.orEmpty()))
    }

    // 거절도 200 이다. 호출자는 사람이 이어받을 사유를 본문의 reason 으로 받는다
    @PostMapping("/original-price-sources")
    fun apply(
        @RequestBody request: OriginalPriceSourceRequest,
        http: HttpServletRequest,
    ): OriginalPriceSourceResponse = OriginalPriceSourceResponse.from(autoApplyService.apply(request.toProposal(), ClientIp.of(http)))
}

data class OpsNoticeRequest(
    val issue: Int?,
    val summary: String?,
)

data class OpsNoticeResponse(
    val posted: Boolean,
)

data class OriginalPriceSourceRequest(
    val ruleId: Long?,
    val host: String?,
    val source: JsonNode?,
    val evidence: List<EvidenceRequest>?,
) {
    data class EvidenceRequest(
        val url: String?,
        val originalPrice: Int?,
    )

    fun toProposal(): OriginalPriceSourceProposal =
        OriginalPriceSourceProposal(
            ruleId = ruleId,
            host = host,
            source = source?.toString().orEmpty(),
            evidence = evidence.orEmpty().map { PriceEvidence(it.url.orEmpty(), it.originalPrice ?: 0) },
        )
}

data class OriginalPriceSourceResponse(
    val applied: Boolean,
    val ruleId: Long?,
    val reason: AutoApplyRejection?,
    val detail: String?,
) {
    companion object {
        fun from(outcome: AutoApplyOutcome): OriginalPriceSourceResponse =
            when (outcome) {
                is AutoApplyOutcome.Applied -> OriginalPriceSourceResponse(true, outcome.ruleId, null, null)
                is AutoApplyOutcome.Rejected -> OriginalPriceSourceResponse(false, null, outcome.reason, outcome.detail)
            }
    }
}
