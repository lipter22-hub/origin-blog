-- ============================================================
-- 执行前先切库（source 方式执行时没有默认库）
USE cms_db;

-- ============================================================
-- cms_db：事务性发件箱 outbox（阶段 4.2 Step 2b-0）
-- 归属：当前 cms-admin（拆剩下的单体）内的"交互域"发布方使用
--       （评论数变化 / 审计日志 / 阅读历史事件）
-- 说明：每个服务用自己的 schema 里的同名表；relay 由 cms-common-outbox 提供。
--       表结构必须与 cms_content.outbox 保持一致（同一套 relay SQL）。
-- ============================================================
CREATE TABLE IF NOT EXISTS `outbox`
(
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '自增主键（relay 按 id 顺序处理）',
    `event_id`      VARCHAR(64)  NOT NULL COMMENT '事件唯一 ID（消费端幂等键）',
    `event_type`    VARCHAR(64)  NOT NULL COMMENT '事件类型，如 COMMENT_COUNT_CHANGED',
    `exchange_name` VARCHAR(128) NOT NULL COMMENT 'RabbitMQ exchange',
    `routing_key`   VARCHAR(128) NOT NULL COMMENT 'RabbitMQ 路由键',
    `payload`       JSON         NOT NULL COMMENT '事件体（JSON 字符串）',
    `status`        TINYINT      NOT NULL DEFAULT 0 COMMENT '0=待投递 1=已投递 2=投递失败（超过重试上限）',
    `retry_count`   INT          NOT NULL DEFAULT 0 COMMENT '已重试次数',
    `next_retry_at` DATETIME     NULL DEFAULT NULL COMMENT '下次可重试时间（NULL=立即）',
    `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `published_at`  DATETIME     NULL DEFAULT NULL COMMENT '投递成功时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_event_id` (`event_id`),
    KEY `idx_status_next_retry` (`status`, `next_retry_at`),
    KEY `idx_created_at` (`created_at`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='事务性发件箱：业务事务内记录事件，relay 投递 MQ（发布方服务专用）';
