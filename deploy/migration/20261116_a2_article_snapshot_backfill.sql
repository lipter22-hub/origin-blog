-- ============================================================
-- A2 回填（2026-11-16）：cms_article → cms_article_snapshot
--
-- 前置：已执行 20261116_a2_article_snapshot.sql（建表）
-- 执行身份：root（主站 cms_db 内两张表都在同库，服务账号可执行，但统一用 root 迁移更稳）
-- 幂等：ON DUPLICATE KEY UPDATE，可重复执行
-- 说明：只回填未删除文章（逻辑删除的文章本来就不该有快照）
-- ============================================================
INSERT INTO cms_article_snapshot (article_id, title, author_id, status, event_at)
SELECT a.id,
       COALESCE(a.title, ''),
       a.author_id,
       a.status,
       UNIX_TIMESTAMP(COALESCE(a.update_time, a.create_time, NOW())) * 1000
FROM cms_article a
WHERE a.deleted = 0
ON DUPLICATE KEY UPDATE title    = VALUES(title),
                        author_id = VALUES(author_id),
                        status    = VALUES(status),
                        event_at  = GREATEST(cms_article_snapshot.event_at, VALUES(event_at));

-- 校验：源表未删除行数 vs 快照行数（应相等）
SELECT (SELECT COUNT(*) FROM cms_article WHERE deleted = 0) AS src_rows,
       (SELECT COUNT(*) FROM cms_article_snapshot)          AS dst_rows;
