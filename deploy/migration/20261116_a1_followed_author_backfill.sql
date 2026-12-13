-- ============================================================
-- A1 回填（2026-11-16）：关注关系 → 内容域投影表
--
-- 前置：content-service 已启动过一次（Flyway V2 已建 cms_content.followed_author）
-- 执行身份：root（需要读 cms_db、写 cms_content；服务账号 cms_content 只能读自己的 schema）
-- 幂等：ON DUPLICATE KEY UPDATE，可重复执行
-- ============================================================
INSERT INTO cms_content.followed_author (follower_id, author_id, event_at)
SELECT f.follower_id,
       f.followed_id,
       UNIX_TIMESTAMP(COALESCE(f.create_time, NOW())) * 1000
FROM cms_db.cms_user_follow f
ON DUPLICATE KEY UPDATE event_at = GREATEST(followed_author.event_at, VALUES(event_at));

-- 校验：源表行数 vs 投影行数（应相等）
SELECT (SELECT COUNT(*) FROM cms_db.cms_user_follow) AS src_rows,
       (SELECT COUNT(*) FROM cms_content.followed_author) AS dst_rows;