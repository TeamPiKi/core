package com.depromeet.piki.admin.extraction

import com.depromeet.piki.admin.audit.AdminAuditAction
import com.depromeet.piki.admin.audit.AdminAuditService
import com.depromeet.piki.common.config.ConditionalOnAdminEnabled
import com.depromeet.piki.common.exception.BaseException
import com.depromeet.piki.contracts.extraction.v1.ExtractionRule
import com.depromeet.piki.product.domain.ProductLink
import com.depromeet.piki.product.rule.AppendOriginalPriceSourceCommand
import com.depromeet.piki.product.rule.ExtractionRuleEntity
import com.depromeet.piki.product.rule.ExtractionRuleJson
import com.depromeet.piki.product.rule.ExtractionRuleRepository
import com.depromeet.piki.product.rule.ExtractionRuleSources
import com.depromeet.piki.product.rule.ExtractionRuleStore
import com.depromeet.piki.product.rule.SaveExtractionRuleCommand
import com.depromeet.piki.product.service.remote.ExtractionRuleProbe
import com.depromeet.piki.product.service.remote.ExtractionRuleProbeResult
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.net.URI
import java.time.Duration

data class OriginalPriceSourceProposal(
    val ruleId: Long?,
    val host: String?,
    val source: String,
    val evidence: List<PriceEvidence>,
)

data class PriceEvidence(
    val url: String,
    val originalPrice: Int,
)

sealed interface AutoApplyOutcome {
    data class Applied(
        val ruleId: Long,
        val alreadyPresent: Boolean = false,
    ) : AutoApplyOutcome

    data class Rejected(
        val reason: AutoApplyRejection,
        val detail: String,
    ) : AutoApplyOutcome
}

enum class AutoApplyRejection(
    val description: String,
) {
    INVALID_PROPOSAL("요청의 대상·자리·근거를 읽지 못함"),
    RULE_NOT_FOUND("자리를 더할 규칙이 없음"),
    RULE_DISABLED("꺼진 규칙"),
    RULE_NOT_HOST("host 규칙이 아님"),
    RULE_DECLARES_NO_DISCOUNT("할인 없음 선언이 있는 규칙. 새 자리가 선언으로 채우던 페이지의 값을 바꿈"),
    HOST_RULE_EXISTS("같은 host 나 그 상위·하위 host 의 규칙이 이미 있음"),
    HOST_MISMATCH("새 규칙의 host 가 문서를 받은 최종 host 와 다름"),
    OTHER_RULE_APPLIES("그 주소에는 다른 규칙이 먼저 적용됨"),
    PROBE_FAILED("시험 추출이 페이지를 받지 못했거나 규칙이 그 페이지에 적용되지 않음"),
    NEW_SOURCE_NOT_READ("새 자리가 값을 읽지 않음. 앞 자리가 이미 읽었거나 새 자리가 못 읽음"),
    VALUE_MISMATCH("새 자리가 읽은 정가가 근거의 정가와 다름"),
    NOT_ABOVE_CURRENT_PRICE("읽은 정가가 판매가보다 크지 않음"),
    SAMPLE_CONFLICT("기존 시험 주소에서 새 자리가 앞 자리와 다른 정가를 읽음"),
    TIMEOUT("시험 추출이 시한을 넘김"),
    RULE_CHANGED("시험하는 사이 규칙이 바뀌거나 꺼짐"),
    RATE_LIMITED("하루 호출 상한 초과"),
}

// 사람용 저장(AdminExtractionRuleService)은 운영자가 시험 값을 본 것이 승인이고, 여기는 사람이 없어 아래 검사가 승인이다.
@Service
@ConditionalOnAdminEnabled
class OriginalPriceSourceAutoApplyService(
    private val ruleRepository: ExtractionRuleRepository,
    private val store: ExtractionRuleStore,
    private val probe: ExtractionRuleProbe,
    private val quota: OpsBotQuota,
    private val auditService: AdminAuditService,
    private val notifier: OpsBotNotifier,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun apply(
        proposal: OriginalPriceSourceProposal,
        clientIp: String?,
    ): AutoApplyOutcome {
        if (!quota.tryConsume()) {
            log.warn("ops bot daily call limit exceeded ip={}", clientIp)
            return AutoApplyOutcome.Rejected(AutoApplyRejection.RATE_LIMITED, "")
        }
        val outcome =
            try {
                decide(proposal)
            } catch (e: Rejection) {
                AutoApplyOutcome.Rejected(e.reason, e.detail)
            }
        record(proposal, outcome, clientIp)
        return outcome
    }

    private fun decide(proposal: OriginalPriceSourceProposal): AutoApplyOutcome.Applied {
        val evidence = evidenceOf(proposal.evidence)
        val budget = Budget()
        if (listOfNotNull(proposal.ruleId, proposal.host).size != 1) {
            reject(AutoApplyRejection.INVALID_PROPOSAL, "ruleId 와 host 가운데 하나만 적어 주세요.")
        }
        return proposal.ruleId?.let { append(it, proposal.source, evidence, budget) }
            ?: create(proposal.host.orEmpty(), proposal.source, evidence, budget)
    }

    private fun append(
        ruleId: Long,
        source: String,
        evidence: List<Evidence>,
        budget: Budget,
    ): AutoApplyOutcome.Applied {
        val entity = ruleRepository.findById(ruleId) ?: reject(AutoApplyRejection.RULE_NOT_FOUND, "#$ruleId")
        val checkedRuleJson = entity.ruleJson
        val current = input { ExtractionRuleJson.parse(checkedRuleJson) }
        if (!entity.enabled) reject(AutoApplyRejection.RULE_DISABLED, "#$ruleId")
        if (current.targetCase != ExtractionRule.TargetCase.HOST) reject(AutoApplyRejection.RULE_NOT_HOST, "#$ruleId")
        if (current.absentOriginalPrice == ExtractionRule.AbsentOriginalPrice.NO_DISCOUNT) {
            reject(AutoApplyRejection.RULE_DECLARES_NO_DISCOUNT, "#$ruleId")
        }
        // 응답을 못 받은 호출자가 같은 제안을 다시 보내도 같은 답을 받는다
        if (input { ExtractionRuleJson.hasOriginalPriceSource(checkedRuleJson, source) }) {
            return AutoApplyOutcome.Applied(ruleId, alreadyPresent = true)
        }
        val named = ExtractionRuleSources.named(ruleId, input { ExtractionRuleJson.appendOriginalPriceSource(checkedRuleJson, source) })
        val newSourceId = named.lastOriginalPriceSourceId()
        val hostRules = hostRules(ruleRepository.findAllByEnabledTrueOrderByIdAsc())
        evidence.forEach {
            val result = probed(it.link, named.rule, budget)
            requireNewSourceRead(result, newSourceId, it.originalPrice)
            requireOwner(result, ruleId, hostRules)
        }
        requireSampleUnchanged(entity, current, named, newSourceId, budget)
        budget.check()
        val append = AppendOriginalPriceSourceCommand(id = ruleId, checkedRuleJson = checkedRuleJson, source = source, actor = ACTOR)
        if (!store.appendOriginalPriceSource(append)) {
            reject(AutoApplyRejection.RULE_CHANGED, "#$ruleId")
        }
        return AutoApplyOutcome.Applied(ruleId)
    }

    private fun create(
        rawHost: String,
        source: String,
        evidence: List<Evidence>,
        budget: Budget,
    ): AutoApplyOutcome.Applied {
        val host = rawHost.trim().lowercase()
        val body = input { ExtractionRuleJson.originalPriceOnly(host, source) }
        val command =
            SaveExtractionRuleCommand(label = host, ruleJson = body, sampleUrl = evidence.first().link.toString(), enabled = true, actor = ACTOR)
        input { store.check(command) }
        val rules = ruleRepository.findAll()
        // 응답을 못 받은 호출자가 같은 제안을 다시 보내도 같은 답을 받는다
        rules.firstOrNull { it.enabled && it.ruleJson == body }?.let { return AutoApplyOutcome.Applied(it.getId(), alreadyPresent = true) }
        // 꺼진 규칙도 본다. 사람이 일부러 끈 몰에 새 규칙을 만들면 그 결정을 뒤집는다
        hostRules(rules).firstOrNull { related(it.host, host) }?.let {
            reject(AutoApplyRejection.HOST_RULE_EXISTS, "#${it.id} ${it.host}")
        }
        // host 규칙이 marker 규칙보다 먼저 적용돼(TeamPiKi/infra contracts/extraction-api.md 7절) marker 규칙이 읽던 값이 통째로 사라진다
        val markerRules = rules.filter { it.enabled }.mapNotNull { markerOnlyRuleOf(it) }
        val named = ExtractionRuleSources.named(UNSAVED_RULE_ID, body)
        val newSourceId = named.lastOriginalPriceSourceId()
        evidence.forEach {
            val result = probed(it.link, named.rule, budget)
            requireNewSourceRead(result, newSourceId, it.originalPrice)
            requireSameHost(result, host)
            markerRules.forEach { marker ->
                if (probe(it.link, marker, budget).matched) reject(AutoApplyRejection.OTHER_RULE_APPLIES, "marker 규칙 #${marker.id}")
            }
        }
        budget.check()
        return AutoApplyOutcome.Applied(store.create(command))
    }

    private fun requireNewSourceRead(
        result: ExtractionRuleProbeResult,
        newSourceId: String,
        expected: Int,
    ) {
        val read =
            result.byRule.originalPrice?.takeIf { newSourceId in result.ruleSourceIds }
                ?: reject(AutoApplyRejection.NEW_SOURCE_NOT_READ, "규칙이 읽은 정가: ${result.byRule.originalPrice ?: "없음"}")
        if (read != expected) reject(AutoApplyRejection.VALUE_MISMATCH, "읽은 정가 $read, 근거의 정가 $expected")
        // 규칙의 값은 공통 규칙의 값을 덮는다. 공통 규칙이 다른 정가를 읽는 페이지는 정가를 못 읽던 페이지가 아니다
        result.byCommon.originalPrice?.takeIf { it != read }?.let {
            reject(AutoApplyRejection.VALUE_MISMATCH, "읽은 정가 $read, 공통 규칙의 정가 $it")
        }
        val currentPrice =
            result.byRule.currentPrice ?: result.byCommon.currentPrice
                ?: reject(AutoApplyRejection.NOT_ABOVE_CURRENT_PRICE, "정가 $read, 판매가 없음")
        // 판매가와 같은 값은 그 자리가 정가 자리라는 근거가 못 된다
        if (read <= currentPrice) reject(AutoApplyRejection.NOT_ABOVE_CURRENT_PRICE, "정가 $read, 판매가 $currentPrice")
    }

    // 시험 추출은 요청의 규칙만 적용해, 더 긴 host 규칙이 그 페이지를 맡고 있어도 대상으로 답한다
    private fun requireOwner(
        result: ExtractionRuleProbeResult,
        ruleId: Long,
        hostRules: List<HostRule>,
    ) {
        val finalHost = finalHostOf(result)
        val owner =
            hostRules
                .filter { finalHost == it.host || finalHost.endsWith(".${it.host}") }
                .maxWithOrNull(compareBy<HostRule> { it.host.length }.thenByDescending { it.id })
        if (owner?.id != ruleId) reject(AutoApplyRejection.OTHER_RULE_APPLIES, "host 규칙 #${owner?.id} ${owner?.host}")
    }

    // host 는 접미 일치라 co.kr 같은 넓은 값도 형식 검사를 통과한다. 문서를 받은 host 로 좁힌다
    private fun requireSameHost(
        result: ExtractionRuleProbeResult,
        host: String,
    ) {
        val finalHost = finalHostOf(result)
        if (finalHost != host && finalHost.removePrefix("www.").removePrefix("m.") != host) {
            reject(AutoApplyRejection.HOST_MISMATCH, "최종 host $finalHost, 제안한 host $host")
        }
    }

    // 렌더 지정이 없는 규칙은 정적 문서에서 정가를 읽으면 렌더 없이 끝나, 앞 자리가 렌더한 화면에서만 읽던 페이지의 정가가 바뀐다
    private fun requireSampleUnchanged(
        entity: ExtractionRuleEntity,
        current: ExtractionRule,
        named: ExtractionRuleSources.NamedRule,
        newSourceId: String,
        budget: Budget,
    ) {
        if (current.fetch == ExtractionRule.FetchMode.RENDER) return
        val sample = linkOrNull(entity.sampleUrl) ?: return
        val merged = probeOrNull(sample, named.rule, budget) ?: return
        if (newSourceId !in merged.ruleSourceIds) return
        val renderedRule =
            current
                .toBuilder()
                .setId(entity.getId())
                .setFetch(ExtractionRule.FetchMode.RENDER)
                .build()
        val before = probeOrNull(sample, renderedRule, budget)?.byRule?.originalPrice ?: return
        if (before != merged.byRule.originalPrice) {
            reject(AutoApplyRejection.SAMPLE_CONFLICT, "${entity.sampleUrl} 앞 자리 $before, 새 자리 ${merged.byRule.originalPrice}")
        }
    }

    private fun probed(
        link: ProductLink,
        rule: ExtractionRule,
        budget: Budget,
    ): ExtractionRuleProbeResult {
        val result = probe(link, rule, budget)
        result.rejection()?.let { reject(AutoApplyRejection.PROBE_FAILED, it) }
        return result
    }

    private fun probe(
        link: ProductLink,
        rule: ExtractionRule,
        budget: Budget,
    ): ExtractionRuleProbeResult {
        budget.check()
        return try {
            probe.probe(link, rule)
        } catch (e: IllegalArgumentException) {
            reject(AutoApplyRejection.PROBE_FAILED, e.message.orEmpty())
        }
    }

    private fun probeOrNull(
        link: ProductLink,
        rule: ExtractionRule,
        budget: Budget,
    ): ExtractionRuleProbeResult? {
        budget.check()
        return try {
            probe.probe(link, rule)
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    private fun evidenceOf(evidence: List<PriceEvidence>): List<Evidence> {
        if (evidence.size !in 1..EVIDENCE_MAX) {
            reject(AutoApplyRejection.INVALID_PROPOSAL, "근거는 1개 이상 ${EVIDENCE_MAX}개 이하로 적어 주세요.")
        }
        return evidence.map {
            if (it.originalPrice <= 0) reject(AutoApplyRejection.INVALID_PROPOSAL, "근거의 정가는 0보다 커야 합니다.")
            val link = linkOrNull(it.url) ?: reject(AutoApplyRejection.INVALID_PROPOSAL, "근거의 주소를 읽지 못했습니다: ${it.url}")
            Evidence(link, it.originalPrice)
        }
    }

    private fun hostRules(rules: List<ExtractionRuleEntity>): List<HostRule> =
        rules.mapNotNull { entity ->
            val rule = runCatching { ExtractionRuleJson.parse(entity.ruleJson) }.getOrNull() ?: return@mapNotNull null
            if (rule.targetCase == ExtractionRule.TargetCase.HOST) HostRule(entity.getId(), rule.host) else null
        }

    // 대상 판정은 정적 문서로 한다. 렌더 지정과 자리를 빼고 실어 페이지를 렌더하지 않게 한다
    private fun markerOnlyRuleOf(entity: ExtractionRuleEntity): ExtractionRule? {
        val rule = runCatching { ExtractionRuleJson.parse(entity.ruleJson) }.getOrNull() ?: return null
        if (rule.targetCase != ExtractionRule.TargetCase.MARKER) return null
        return ExtractionRule.newBuilder().setId(entity.getId()).setMarker(rule.marker).build()
    }

    private fun related(
        a: String,
        b: String,
    ): Boolean = a == b || a.endsWith(".$b") || b.endsWith(".$a")

    private fun finalHostOf(result: ExtractionRuleProbeResult): String =
        result.finalUrl
            ?.let { runCatching { URI.create(it).host }.getOrNull() }
            ?.trimEnd('.')
            ?.lowercase()
            ?: reject(AutoApplyRejection.PROBE_FAILED, "문서의 최종 주소를 받지 못했습니다.")

    private fun linkOrNull(url: String): ProductLink? =
        try {
            ProductLink.parse(url)
        } catch (e: BaseException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }

    private fun <T> input(block: () -> T): T =
        try {
            block()
        } catch (e: IllegalArgumentException) {
            reject(AutoApplyRejection.INVALID_PROPOSAL, e.message.orEmpty())
        }

    private fun record(
        proposal: OriginalPriceSourceProposal,
        outcome: AutoApplyOutcome,
        clientIp: String?,
    ) {
        when (outcome) {
            is AutoApplyOutcome.Applied -> {
                log.info("ops bot original price source applied rule={} alreadyPresent={}", outcome.ruleId, outcome.alreadyPresent)
                if (outcome.alreadyPresent) return
                auditService.record(ACTOR, AdminAuditAction.EXTRACTION_RULE_UPDATE, "#${outcome.ruleId} 정가 자리 자동 반영", clientIp)
                notifier.applied(proposal, outcome.ruleId)
            }
            is AutoApplyOutcome.Rejected -> {
                log.info(
                    "ops bot original price source rejected reason={} rule={} host={} detail=\"{}\"",
                    outcome.reason,
                    proposal.ruleId,
                    proposal.host,
                    outcome.detail,
                )
                notifier.rejected(proposal, outcome)
            }
        }
    }

    private fun reject(
        reason: AutoApplyRejection,
        detail: String,
    ): Nothing = throw Rejection(reason, detail)

    private class Rejection(
        val reason: AutoApplyRejection,
        val detail: String,
    ) : RuntimeException()

    private class Evidence(
        val link: ProductLink,
        val originalPrice: Int,
    )

    private class HostRule(
        val id: Long,
        val host: String,
    )

    // 앞단 프록시가 60초에 응답을 끊는다. 그 뒤에 저장하면 호출자는 실패로 알고 규칙은 바뀐다
    private inner class Budget {
        private val deadline = System.nanoTime() + BUDGET.toNanos()

        fun check() {
            if (System.nanoTime() > deadline) reject(AutoApplyRejection.TIMEOUT, "${BUDGET.toSeconds()}초")
        }
    }

    companion object {
        internal const val ACTOR = "ops-bot"
        private const val EVIDENCE_MAX = 2
        private const val UNSAVED_RULE_ID = 0L
        private val BUDGET: Duration = Duration.ofSeconds(45)
    }
}
