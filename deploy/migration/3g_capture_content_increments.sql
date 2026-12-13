-- [已废弃] 3G 步骤 9 前的一次性增量捕获脚本；旧表已删，不再适用，保留作历史参考
-- 3G 切换：捕获内容域侧增量（复制前执行）
--
-- 背景（3F 后产生、复制会丢的"内容域侧真实增量"）：
--   · 公开阅读经 BFF→内容域，views 增量落在 cms_content.cms_article
--   · 公开点赞/收藏落在 cms_content.cms_article_like / cms_article_favorite
-- 3G 的复制是"DELETE cms_content 全部 + 从 cms_db 重灌"，这些增量会被静默覆盖。
--
-- 执行时机：**冻结写之后、执行 20261116_step3_copy_content_data.sql 之前**
-- 执行身份：root（跨 schema）
--
-- 若项目决定"接受计数丢失"（个人项目默认），可不执行本文件与 reapply 文件。

USE cms_content;

-- 1) 每篇文章的 views 增量（只在内容域 > 主站时记正差）
DROP TABLE IF EXISTS cms_content._3g_view_delta;
CREATE TABLE cms_content._3g_view_delta AS
SELECT c.id AS article_id,
       GREATEST(c.views - COALESCE(d.views, 0), 0) AS delta_views
FROM cms_content.cms_article c
LEFT JOIN cms_db.cms_article d ON d.id = c.id;

-- 2) 内容域独有的点赞行（3F 后新产生的真实点赞）
DROP TABLE IF EXISTS cms_content._3g_like_extra;
CREATE TABLE cms_content._3g_like_extra AS
SELECT l.*
FROM cms_content.cms_article_like l
LEFT JOIN cms_db.cms_article_like d ON d.id = l.id
WHERE d.id IS NULL;

-- 3) 内容域独有的收藏行
DROP TABLE IF EXISTS cms_content._3g_fav_extra;
CREATE TABLE cms_content._3g_fav_extra AS
SELECT f.*
FROM cms_content.cms_article_favorite f
LEFT JOIN cms_db.cms_article_favorite d ON d.id = f.id
WHERE d.id IS NULL;

-- 4) 捕获结果预览（应只有少量行；记录到变更日志）
SELECT CONCAT('view delta rows=', COUNT(*), ' totalDelta=', COALESCE(SUM(delta_views), 0)) AS captured FROM cms_content._3g_view_delta;
SELECT CONCAT('like extra rows=', COUNT(*)) AS captured FROM cms_content._3g_like_extra;
SELECT CONCAT('favorite extra rows=', COUNT(*)) AS captured FROM cms_content._3g_fav_extra;
