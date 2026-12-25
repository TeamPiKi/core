package com.depromeet.piki.admin.extraction

import com.depromeet.piki.admin.audit.AdminAuditAction
import com.depromeet.piki.admin.audit.AdminAuditService
import com.depromeet.piki.common.config.ConditionalOnAdminEnabled
import com.depromeet.piki.contracts.extraction.v1.ExtractionRule
import com.depromeet.piki.product.rule.CommonRuleDomainEntity
import com.depromeet.piki.product.rule.CommonRuleDomainJpaRepository
import com.depromeet.piki.product.rule.ExtractionRuleJpaRepository
import com.depromeet.piki.product.rule.ExtractionRuleJson
import com.depromeet.piki.product.service.remote.ExtractionRuleProbe
import com.depromeet.piki.product.service.remote.ExtractionRuleProbeResult
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.stereotype.Service
import java.security.MessageDigest
import java.time.LocalDateTime
import java.util.HexFormat

// 트랜잭션을 두지 않는 이유는 AdminExtractionRuleService 와 같다(시험 추출이 외부 호출).
@Service
@ConditionalOnAdminEnabled
class AdminCommonRuleDomainService(
    private val repository: CommonRuleDomainJpaRepository,
    private val ruleRepository: ExtractionRuleJpaRepository,
    private val probe: ExtractionRuleProbe,
    private val auditService: AdminAuditService,
) {
    fun list(): List<CommonRuleDomainView> = repository.findAll().sortedBy { it.domain }.map { CommonRuleDomainView.from(it) }

    // 확인 값에 읽힌 값이 들어 있어, 화면에서 본 값과 지금 읽힌 값이 다르면 저장되지 않는다
    fun register(
        draft: CommonRuleDomainDraft,
        confirmation: String?,
        actor: String,
        clientIp: String?,
    ): CommonRuleDomainOutcome {
        val domain = draft.domain.trim().lowercase()
        val memo = draft.memo.trim()
        val hostOnly = ExtractionRuleJson.hostOnly(domain)
        require(memo.length <= CommonRuleDomainEntity.MEMO_MAX_LENGTH) { "메모는 ${CommonRuleDomainEntity.MEMO_MAX_LENGTH}자 이내로 적어 주세요." }
        require(!hasEnabledRule(domain)) { MESSAGE_HAS_RULE }
        val link = parseSampleLink(draft.sampleUrl)

        val result = probe.probe(link, hostOnly)
        require(result.matched) { "이 상품 주소는 $domain 의 것이 아닙니다 (최종 주소: ${result.finalUrl ?: "알 수 없음"})." }
        val notRead = MESSAGE_NOT_READ + if (result.byCommon.isEmpty()) " ${ExtractionRuleProbeResult.MESSAGE_MAYBE_BLOCKED}" else ""
        val name = result.byCommon.name?.takeIf { it.isNotBlank() } ?: throw IllegalArgumentException(notRead)
        val currentPrice = result.byCommon.currentPrice ?: throw IllegalArgumentException(notRead)
        val reading =
            CommonRuleReading(
                name = name.take(CommonRuleDomainEntity.PRODUCT_NAME_MAX_LENGTH),
                currentPrice = currentPrice,
                originalPrice = result.byCommon.originalPrice,
                confirmation = "",
            ).let { it.copy(confirmation = confirmationOf(domain, link.value.toString(), it)) }
        val existing = repository.findByDomain(domain)
        if (confirmation != reading.confirmation) {
            return CommonRuleDomainOutcome.NeedsConfirmation(reading, existing?.let { CommonRuleDomainView.from(it) })
        }
        val before = existing?.let { " (이전 ${prices(it.currentPrice, it.originalPrice)})" } ?: ""
        val entity =
            existing?.apply { reconfirm(link.value.toString(), reading.name, reading.currentPrice, reading.originalPrice, memo, actor) }
                ?: CommonRuleDomainEntity(domain, link.value.toString(), reading.name, reading.currentPrice, reading.originalPrice, memo, actor)
        try {
            repository.saveAndFlush(entity)
        } catch (e: DataIntegrityViolationException) {
            throw IllegalArgumentException(MESSAGE_CONFLICT)
        } catch (e: ObjectOptimisticLockingFailureException) {
            throw IllegalArgumentException(MESSAGE_CONFLICT)
        }
        auditService.record(
            actor,
            AdminAuditAction.EXTRACTION_RULE_UPDATE,
            "공통 규칙 처리 $domain ${existing?.let { "다시 확인" } ?: "등록"} ${prices(reading.currentPrice, reading.originalPrice)}$before",
            clientIp,
        )
        return CommonRuleDomainOutcome.Saved
    }

    fun delete(
        id: Long,
        actor: String,
        clientIp: String?,
    ) {
        val entity = repository.findById(id).orElseThrow { IllegalArgumentException("없는 항목입니다.") }
        repository.delete(entity)
        auditService.record(actor, AdminAuditAction.EXTRACTION_RULE_UPDATE, "공통 규칙 처리 ${entity.domain} 삭제", clientIp)
    }

    // 규칙의 host 는 그 서브도메인에도 적용된다(계약 extraction.proto). 표식 규칙은 도메인으로 묶이지 않아 가려내지 못한다
    private fun hasEnabledRule(domain: String): Boolean =
        ruleRepository.findAllByEnabledTrueOrderByIdAsc().any { entity ->
            val rule = runCatching { ExtractionRuleJson.parse(entity.ruleJson) }.getOrNull()
            rule?.targetCase == ExtractionRule.TargetCase.HOST && (domain == rule.host || domain.endsWith(".${rule.host}"))
        }

    private fun prices(
        currentPrice: Int,
        originalPrice: Int?,
    ): String = "판매가 $currentPrice 정가 ${originalPrice ?: "없음"}"

    private fun confirmationOf(
        domain: String,
        sampleUrl: String,
        reading: CommonRuleReading,
    ): String =
        HexFormat.of().formatHex(
            MessageDigest
                .getInstance("SHA-256")
                .digest("$domain\n$sampleUrl\n${reading.name}\n${reading.currentPrice}\n${reading.originalPrice}".toByteArray()),
        )

    companion object {
        internal const val MESSAGE_HAS_RULE = "이 도메인에는 켜진 몰별 규칙이 있습니다. 규칙으로 읽는 도메인은 여기에 등록하지 않습니다."
        internal const val MESSAGE_NOT_READ = "공통 규칙이 이름이나 판매가를 읽지 못해 등록할 수 없습니다."
        internal const val MESSAGE_CONFLICT = "그 사이 다른 운영자가 같은 도메인을 고쳤습니다. 목록을 확인한 뒤 다시 등록해 주세요."
    }
}

data class CommonRuleDomainDraft(
    val domain: String,
    val sampleUrl: String,
    val memo: String,
)

data class CommonRuleReading(
    val name: String,
    val currentPrice: Int,
    val originalPrice: Int?,
    val confirmation: String,
)

sealed interface CommonRuleDomainOutcome {
    data object Saved : CommonRuleDomainOutcome

    data class NeedsConfirmation(
        val reading: CommonRuleReading,
        val previous: CommonRuleDomainView?,
    ) : CommonRuleDomainOutcome
}

data class CommonRuleDomainView(
    val id: Long,
    val domain: String,
    val sampleUrl: String,
    val productName: String,
    val currentPrice: Int,
    val originalPrice: Int?,
    val memo: String,
    val confirmedBy: String,
    val confirmedAt: LocalDateTime,
) {
    companion object {
        fun from(entity: CommonRuleDomainEntity): CommonRuleDomainView =
            CommonRuleDomainView(
                id = entity.getId(),
                domain = entity.domain,
                sampleUrl = entity.sampleUrl,
                productName = entity.productName,
                currentPrice = entity.currentPrice,
                originalPrice = entity.originalPrice,
                memo = entity.memo,
                confirmedBy = entity.confirmedBy,
                confirmedAt = entity.confirmedAt,
            )
    }
}
