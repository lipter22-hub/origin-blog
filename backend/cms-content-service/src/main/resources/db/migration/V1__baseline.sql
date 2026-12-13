-- ============================================================
-- cms_content 基线（阶段 4.2 Step 1）
--
-- 标准约定 §5：DDL 只用 Flyway 管理，禁止手工在数据库里执行建表语句。
-- 追加变更请新建 V2__xxx.sql、V3__xxx.sql，不要改本文件（Flyway 校验 checksum）。
-- ============================================================

-- ------------------------------------------------------------
-- 事务性发件箱（outbox）
--
-- 业务事务内写一条事件，relay 异步投递到 MQ，保证"业务成功 = 事件一定不会丢"。
-- 消费端按 event_id 幂等（至少一次投递语义）。
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `outbox`
(
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '自增主键（relay 按 id 顺序处理）',
    `event_id`     VARCHAR(64)  NOT NULL COMMENT '事件唯一 ID（消费端幂等键）',
    `event_type`   VARCHAR(64)  NOT NULL COMMENT '事件类型，如 ARTICLE_PUBLISHED',
    `exchange_name` VARCHAR(128) NOT NULL COMMENT 'RabbitMQ exchange',
    `routing_key`  VARCHAR(128) NOT NULL COMMENT 'RabbitMQ 路由键',
    `payload`      JSON         NOT NULL COMMENT '事件体（JSON 字符串）',
    `status`       TINYINT      NOT NULL DEFAULT 0 COMMENT '0=待投递 1=已投递 2=投递失败（超上限）',
    `retry_count`  INT          NOT NULL DEFAULT 0 COMMENT '已重试次数',
    `next_retry_at` DATETIME    NULL DEFAULT NULL COMMENT '下次可重试时间（NULL=立即）',
    `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `published_at` DATETIME     NULL DEFAULT NULL COMMENT '投递成功时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_event_id` (`event_id`),
    KEY `idx_status_next_retry` (`status`, `next_retry_at`),
    KEY `idx_created_at` (`created_at`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='事务性发件箱：业务事务内记录事件，relay 投递 MQ';
