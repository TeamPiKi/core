-- 몰별 규칙 없이 공통 규칙으로 읽히는 것을 사람이 확인한 도메인(#1354). 추출 경로는 읽지 않는다.
-- deleted_at 칸은 LongBaseEntity 의 컬럼 규약이라 두되 쓰지 않는다(늘 NULL). 삭제는 행을 지운다.
CREATE TABLE common_rule_domains (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    domain          VARCHAR(253)  NOT NULL,
    sample_url      VARCHAR(2048) NOT NULL,
    product_name    VARCHAR(500)  NOT NULL,
    current_price   INT           NOT NULL,
    -- 할인 없는 상품으로 확인했으면 NULL
    original_price  INT           NULL,
    memo            VARCHAR(200)  NOT NULL,
    -- 백오피스 작업자 이름
    confirmed_by    VARCHAR(50)   NOT NULL,
    confirmed_at    DATETIME(6)   NOT NULL,
    created_at      DATETIME(6)   NOT NULL,
    updated_at      DATETIME(6)   NOT NULL,
    deleted_at      DATETIME(6)   NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_common_rule_domains_domain (domain)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
