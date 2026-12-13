-- ============================================================
-- V2：关注关系读模型投影表（A1，2026-11-16）
--
-- 背景：关注流（orderBy=followed）在内容域实现。内容域不能读交互域的
--       cms_user_follow，也不能在读路径上同步反向调用交互域。
--       因此交互域发布 FollowChangedEvent，内容域维护本投影表。
--
-- 维护方：FollowChangedConsumer（关注=UPSERT，取关=DELETE，天然幂等）
-- 回填：  部署时执行 deploy/migration/20261116_a1_followed_author_backfill.sql
-- 查询：  内容域按 follower_id 取 author_id 列表，再按 authorIds 过滤文章
-- ============================================================
CREATE TABLE IF NOT EXISTS `followed_author`
(
    `follower_id` BIGINT   NOT NULL COMMENT '关注者（粉丝）用户ID',
    `author_id`   BIGINT   NOT NULL COMMENT '被关注者（作者）用户ID',
    `event_at`    BIGINT   NOT NULL COMMENT '最近一次事件时间戳（毫秒），用于排查/幂等判断',
    `created_at`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '投影写入时间',
    PRIMARY KEY (`follower_id`, `author_id`),
    KEY `idx_author` (`author_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='关注关系读模型投影（CQRS；由 FollowChangedEvent 维护）';
