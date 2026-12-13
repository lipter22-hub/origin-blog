-- [已废弃] 3G 步骤 9 前的一次性增量回灌脚本；旧表已删，不再适用，保留作历史参考
-- 3G 切换：回灌内容域侧增量（复制完成后执行）
--
-- 前置：必须先执行 3g_capture_content_increments.sql（复制前捕获）
-- 时机：20261116_step3_copy_content_data.sql 完成之后、清缓存/切网关之前
-- 执行身份：root
--
-- 效果：
--   · views 按捕获的增量加回（取"内容域 ≥ 主站"的差值，不重复计数）
--   · 3F 后新产生的点赞/收藏行补回（按主键幂等，IGNORE 已存在）
--   · 重算文章点赞/收藏计数列，保证与明细表一致

USE cms_content;

-- 1) 回灌 views 增量（仅对复制后仍存在的文章）
UPDATE cms_content.cms_article a
JOIN cms_content._3g_view_delta v ON v.article_id = a.id
SET a.views = a.views + v.delta_views;

-- 2) 补回内容域独有的点赞行
INSERT IGNORE INTO cms_content.cms_article_like
SELECT * FROM cms_content._3g_like_extra;

-- 3) 补回内容域独有的收藏行
INSERT IGNORE INTO cms_content.cms_article_favorite
SELECT * FROM cms_content._3g_fav_extra;

-- 4) 重算计数列（与明细表对齐，避免增量行插入后计数不同步）
UPDATE cms_content.cms_article a
LEFT JOIN (SELECT article_id, COUNT(*) AS c FROM cms_content.cms_article_like GROUP BY article_id) l
       ON l.article_id = a.id
SET a.likes = COALESCE(l.c, 0);

UPDATE cms_content.cms_article a
LEFT JOIN (SELECT article_id, COUNT(*) AS c FROM cms_content.cms_article_favorite GROUP BY article_id) f
       ON f.article_id = a.id
SET a.favorites = COALESCE(f.c, 0);

-- 5) 清理临时表
DROP TABLE IF EXISTS cms_content._3g_view_delta;
DROP TABLE IF EXISTS cms_content._3g_like_extra;
DROP TABLE IF EXISTS cms_content._3g_fav_extra;

SELECT 'content increments re-applied' AS result;
