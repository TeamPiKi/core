-- 스트림 전환 전 큐가 집은 행. 지금 코드는 진행 중을 PENDING 하나로 다룸
UPDATE item_parse_outbox SET status = 'PENDING' WHERE status = 'PROCESSING';

ALTER TABLE item_parse_outbox DROP COLUMN recovery_count;
