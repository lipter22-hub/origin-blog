-- ============================================================
-- Step 2b-3：审计日志事件化
-- cms_audit_log 增加 event_id（消费端幂等键：outbox eventId → AMQP messageId → 本列唯一索引）
-- ============================================================
USE cms_db;

ALTER TABLE `cms_audit_log`
    ADD COLUMN `event_id` VARCHAR(64) NULL DEFAULT NULL
        COMMENT '事件ID（消费端幂等键；outbox eventId 经 AMQP messageId 传递）' AFTER `id`,
    ADD UNIQUE KEY `uk_event_id` (`event_id`);
