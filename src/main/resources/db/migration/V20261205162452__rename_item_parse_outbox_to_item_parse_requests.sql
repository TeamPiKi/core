RENAME TABLE item_parse_outbox TO item_parse_requests;

ALTER TABLE item_parse_requests
    RENAME INDEX idx_item_parse_outbox_slot TO idx_item_parse_requests_slot,
    RENAME INDEX idx_item_parse_outbox_status_created_at TO idx_item_parse_requests_status_created_at;

-- 배포 중 옛 버전이 옛 이름으로 읽고 쓰는 통로. 옛 버전이 모두 내려간 뒤 다음 단계에서 삭제
CREATE VIEW item_parse_outbox AS SELECT * FROM item_parse_requests;
