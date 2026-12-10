-- 12월 인스타그램 스토리 이벤트 응모(#1370). 경품 발송이 끝나면 행째 파기한다(늦어도 2027-01-31).
-- 개인정보 수집·이용 동의는 필수라 행이 있으면 동의한 것이고, 동의 시각은 created_at 이다.
CREATE TABLE giveaway_entries (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    user_id            BINARY(16)   NOT NULL,
    instagram_id       VARCHAR(30)  NOT NULL,
    email              VARCHAR(254) NOT NULL,
    capture_image_key  VARCHAR(255) NOT NULL,
    marketing_agreed   BOOLEAN      NOT NULL,
    created_at         DATETIME(6)  NOT NULL,
    updated_at         DATETIME(6)  NOT NULL,
    -- 컬럼 규약상 존재할 뿐 쓰지 않는다
    deleted_at         DATETIME(6)  NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_giveaway_entries_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
