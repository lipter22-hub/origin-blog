-- ============================================================
-- Step 3 数据复制预演结果核对（2026-11-16）
--
-- 目的：除行数/校验和外，再核对"内容是否真的一致"：
--   · 文章正文长度总和、标题哈希
--   · 自增起点是否覆盖源库最大 id（防止切换后新 id 冲突）
-- ============================================================

-- 1) 文章正文/数量对比
SELECT (SELECT COUNT(*) FROM cms_db.cms_article)                             AS src_cnt,
       (SELECT COUNT(*) FROM cms_content.cms_article)                        AS dst_cnt,
       (SELECT SUM(CHAR_LENGTH(content)) FROM cms_db.cms_article)            AS src_content_len,
       (SELECT SUM(CHAR_LENGTH(content)) FROM cms_content.cms_article)       AS dst_content_len,
       (SELECT MD5(GROUP_CONCAT(title ORDER BY id)) FROM cms_db.cms_article) AS src_title_md5,
       (SELECT MD5(GROUP_CONCAT(title ORDER BY id)) FROM cms_content.cms_article) AS dst_title_md5;

-- 2) 自增起点核查（目标 AUTO_INCREMENT 必须 > 源最大 id）
SELECT t.TABLE_NAME,
       src.AUTO_INCREMENT AS src_next_id,
       t.AUTO_INCREMENT   AS dst_next_id,
       (SELECT MAX(id) FROM cms_db.cms_article) AS article_max_id
FROM information_schema.TABLES t
JOIN information_schema.TABLES src
  ON src.TABLE_SCHEMA = 'cms_db' AND src.TABLE_NAME = t.TABLE_NAME
WHERE t.TABLE_SCHEMA = 'cms_content'
  AND t.TABLE_NAME IN ('cms_article', 'cms_category', 'cms_tag', 'cms_series', 'cms_page', 'cms_attachment');
