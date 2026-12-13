-- 몰별 규칙의 자리마다 마지막으로 값을 읽은 때(#1374). 자리 이름은 배포본을 만들 때 규칙 id·필드·자리 내용에서 나온다.
-- 행은 배포 때만 생기고 추출 결과를 받을 때는 갱신만 한다. 본문에서 지운 자리의 행은 남긴다(화면은 지금 본문의 자리만 보여 줌).
-- 자리 이름이 기본 키다. 배포본이 바뀔 때마다 그 규칙의 자리를 다시 넣으므로(INSERT IGNORE) 자동 증가 키는 빈 번호만 쌓는다.
CREATE TABLE extraction_rule_sources (
    source_id           CHAR(16)     NOT NULL,
    extraction_rule_id  BIGINT       NOT NULL,
    created_at          DATETIME(6)  NOT NULL,
    last_read_at        DATETIME(6)  NULL,
    PRIMARY KEY (source_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
