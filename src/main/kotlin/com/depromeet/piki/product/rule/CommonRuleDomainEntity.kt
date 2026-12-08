package com.depromeet.piki.product.rule

import com.depromeet.piki.common.domain.LongBaseEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import java.time.LocalDateTime

// 몰별 규칙 없이 공통 규칙으로 읽히는 것을 사람이 확인한 도메인. 추출 경로는 이 표를 읽지 않는다.
@Entity
@Table(name = "common_rule_domains")
class CommonRuleDomainEntity(
    @Column(nullable = false, length = DOMAIN_MAX_LENGTH)
    val domain: String,
    sampleUrl: String,
    productName: String,
    currentPrice: Int,
    originalPrice: Int?,
    memo: String,
    confirmedBy: String,
) : LongBaseEntity() {
    @Column(nullable = false, length = SAMPLE_URL_MAX_LENGTH)
    var sampleUrl: String = sampleUrl
        protected set

    @Column(nullable = false, length = PRODUCT_NAME_MAX_LENGTH)
    var productName: String = productName
        protected set

    @Column(nullable = false)
    var currentPrice: Int = currentPrice
        protected set

    @Column
    var originalPrice: Int? = originalPrice
        protected set

    @Column(nullable = false, length = MEMO_MAX_LENGTH)
    var memo: String = memo
        protected set

    @Column(nullable = false, length = 50)
    var confirmedBy: String = confirmedBy
        protected set

    @Column(nullable = false)
    var confirmedAt: LocalDateTime = LocalDateTime.now()
        protected set

    init {
        validate(sampleUrl, productName, memo)
    }

    fun reconfirm(
        sampleUrl: String,
        productName: String,
        currentPrice: Int,
        originalPrice: Int?,
        memo: String,
        confirmedBy: String,
    ) {
        validate(sampleUrl, productName, memo)
        this.sampleUrl = sampleUrl
        this.productName = productName
        this.currentPrice = currentPrice
        this.originalPrice = originalPrice
        this.memo = memo
        this.confirmedBy = confirmedBy
        this.confirmedAt = LocalDateTime.now()
    }

    private fun validate(
        sampleUrl: String,
        productName: String,
        memo: String,
    ) {
        require(domain.isNotBlank() && domain.length <= DOMAIN_MAX_LENGTH) { "domain 길이가 범위를 벗어났습니다." }
        require(sampleUrl.isNotBlank() && sampleUrl.length <= SAMPLE_URL_MAX_LENGTH) { "sampleUrl 길이가 범위를 벗어났습니다." }
        require(productName.isNotBlank() && productName.length <= PRODUCT_NAME_MAX_LENGTH) { "productName 길이가 범위를 벗어났습니다." }
        require(memo.length <= MEMO_MAX_LENGTH) { "memo 길이가 범위를 벗어났습니다." }
    }

    companion object {
        const val DOMAIN_MAX_LENGTH = 253
        const val SAMPLE_URL_MAX_LENGTH = 2048
        const val PRODUCT_NAME_MAX_LENGTH = 500
        const val MEMO_MAX_LENGTH = 200
    }
}

interface CommonRuleDomainJpaRepository : JpaRepository<CommonRuleDomainEntity, Long> {
    fun findByDomain(domain: String): CommonRuleDomainEntity?
}
