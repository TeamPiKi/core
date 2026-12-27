package com.depromeet.piki.product.rule

import java.time.LocalDateTime

// 몰별 규칙의 자리마다 마지막으로 값을 읽은 때. 자리 이름은 ExtractionRuleSources 가 만든다.
//
// 행은 배포할 때만 생기고 추출 결과를 받을 때는 갱신만 한다. dev 도 운영 배포본에서 나온 이름을 결과로 받는데
// (extractor 한 대가 운영 배포본만 읽음), 대개 그 이름의 행이 dev 에 없어 바뀌지 않는다. 규칙 id 와 자리가 운영과
// 같은 dev 규칙은 운영 결과로 갱신될 수 있고, 영향은 dev 화면뿐이다.
interface ExtractionRuleSourceRepository {
    fun register(
        sources: List<RuleSourceKey>,
        now: LocalDateTime,
    )

    fun markRead(
        sourceIds: Collection<String>,
        now: LocalDateTime,
    )

    fun findUsage(sourceIds: Collection<String>): Map<String, RuleSourceUsage>
}

// createdAt 은 이 자리의 기록을 시작한 때(이 기능 전에 있던 자리는 첫 배포 시각)
data class RuleSourceUsage(
    val sourceId: String,
    val createdAt: LocalDateTime,
    val lastReadAt: LocalDateTime?,
)
