-- ============================================================
-- A2 迁移（2026-11-16）：文章快照读模型（交互域）
--
-- 归属：交互域（当前在 cms-admin 的 comment 模块；4.3 拆 interaction-service 时随评论一起走）
-- 维护：ArticleSnapshotConsumer（内容域发 ARTICLE_SNAPSHOT_CHANGED 事件）
-- 用途：替代评论模块 4 处对 ArticleService 的读依赖
--       （getArticleBrief ×3：评论创建校验/禁用通知/删除通知；getArticleTitles ×1：评论列表标题）
-- 回填：deploy/migration/20261116_a2_article_snapshot_backfill.sql
-- ============================================================
CREATE TABLE IF NOT EXISTS `cms_article_snapshot`
(
    `article_id` bigint       NOT NULL COMMENT '文章ID（与内容域 cms_article.id 对应）',
    `title`      varchar(200) NOT NULL DEFAULT '' COMMENT '标题快照',
    `author_id`  bigint       NULL COMMENT '作者ID快照',
    `status`     tinyint      NOT NULL DEFAULT 0 COMMENT '状态快照：0草稿 1已发布 2已下架',
    `event_at`   bigint       NOT NULL DEFAULT 0 COMMENT '最近一次事件时间戳（毫秒）',
    `updated_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '投影更新时间',
    PRIMARY KEY (`article_id`),
    KEY `idx_author` (`author_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT ='文章快照读模型（CQRS；由 ARTICLE_SNAPSHOT_CHANGED 维护）';
