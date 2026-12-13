-- [已废弃] 3G 步骤（2026-11-18）已执行完毕；cms_db 11 张旧内容表已于 2026-11-19 删除，本脚本不再可用（保留作回滚/历史参考）
-- ============================================================
-- Step 3 数据复制（2026-11-16）：cms_db 内容表 → cms_content
--
-- 执行身份：root（跨 schema；服务账号 cms_content 只有自己 schema 的权限）
-- 执行时机：
--   ① 现在（预演）：验证 DDL 兼容、复制 SQL 正确、行数一致
--   ② 正式切换前（停 cms-admin 写入后）再执行一次，刷新为最新数据
-- 幂等：先 DELETE 目标表再 INSERT，可重复执行
--
-- 表顺序：父表 → 子表（即使关闭外键检查，保持顺序更直观）
-- 校验：文件末尾输出源/目标行数与 CHECKSUM TABLE 对比
-- ============================================================

SET FOREIGN_KEY_CHECKS = 0;

-- 子表先删（避免外键顺序问题；本脚本 FK 已关闭）
DELETE FROM cms_content.cms_article_favorite;
DELETE FROM cms_content.cms_article_like;
DELETE FROM cms_content.cms_article_version;
DELETE FROM cms_content.cms_series_article;
DELETE FROM cms_content.cms_article_tag;
DELETE FROM cms_content.cms_attachment;
DELETE FROM cms_content.cms_article;
DELETE FROM cms_content.cms_page;
DELETE FROM cms_content.cms_series;
DELETE FROM cms_content.cms_tag;
DELETE FROM cms_content.cms_category;

-- 父表 → 子表复制（列顺序与 V3 DDL 完全一致）
INSERT INTO cms_content.cms_category          SELECT * FROM cms_db.cms_category;
INSERT INTO cms_content.cms_tag               SELECT * FROM cms_db.cms_tag;
INSERT INTO cms_content.cms_series            SELECT * FROM cms_db.cms_series;
INSERT INTO cms_content.cms_page              SELECT * FROM cms_db.cms_page;
INSERT INTO cms_content.cms_article           SELECT * FROM cms_db.cms_article;
INSERT INTO cms_content.cms_article_tag       SELECT * FROM cms_db.cms_article_tag;
INSERT INTO cms_content.cms_series_article    SELECT * FROM cms_db.cms_series_article;
INSERT INTO cms_content.cms_article_version   SELECT * FROM cms_db.cms_article_version;
INSERT INTO cms_content.cms_article_like      SELECT * FROM cms_db.cms_article_like;
INSERT INTO cms_content.cms_article_favorite  SELECT * FROM cms_db.cms_article_favorite;
INSERT INTO cms_content.cms_attachment        SELECT * FROM cms_db.cms_attachment;

SET FOREIGN_KEY_CHECKS = 1;

-- ------------------------------------------------------------
-- 校验 1：逐表行数对比（src_rows 应等于 dst_rows）
-- ------------------------------------------------------------
SELECT 'cms_category' AS table_name,
       (SELECT COUNT(*) FROM cms_db.cms_category) AS src_rows,
       (SELECT COUNT(*) FROM cms_content.cms_category) AS dst_rows
UNION ALL SELECT 'cms_tag',
       (SELECT COUNT(*) FROM cms_db.cms_tag), (SELECT COUNT(*) FROM cms_content.cms_tag)
UNION ALL SELECT 'cms_series',
       (SELECT COUNT(*) FROM cms_db.cms_series), (SELECT COUNT(*) FROM cms_content.cms_series)
UNION ALL SELECT 'cms_page',
       (SELECT COUNT(*) FROM cms_db.cms_page), (SELECT COUNT(*) FROM cms_content.cms_page)
UNION ALL SELECT 'cms_article',
       (SELECT COUNT(*) FROM cms_db.cms_article), (SELECT COUNT(*) FROM cms_content.cms_article)
UNION ALL SELECT 'cms_article_tag',
       (SELECT COUNT(*) FROM cms_db.cms_article_tag), (SELECT COUNT(*) FROM cms_content.cms_article_tag)
UNION ALL SELECT 'cms_series_article',
       (SELECT COUNT(*) FROM cms_db.cms_series_article), (SELECT COUNT(*) FROM cms_content.cms_series_article)
UNION ALL SELECT 'cms_article_version',
       (SELECT COUNT(*) FROM cms_db.cms_article_version), (SELECT COUNT(*) FROM cms_content.cms_article_version)
UNION ALL SELECT 'cms_article_like',
       (SELECT COUNT(*) FROM cms_db.cms_article_like), (SELECT COUNT(*) FROM cms_content.cms_article_like)
UNION ALL SELECT 'cms_article_favorite',
       (SELECT COUNT(*) FROM cms_db.cms_article_favorite), (SELECT COUNT(*) FROM cms_content.cms_article_favorite)
UNION ALL SELECT 'cms_attachment',
       (SELECT COUNT(*) FROM cms_db.cms_attachment), (SELECT COUNT(*) FROM cms_content.cms_attachment);

-- ------------------------------------------------------------
-- 校验 2：关键表的行级校验和（长度/内容变化都能发现）
-- ------------------------------------------------------------
CHECKSUM TABLE cms_db.cms_article, cms_content.cms_article;
CHECKSUM TABLE cms_db.cms_category, cms_content.cms_category;
CHECKSUM TABLE cms_db.cms_article_tag, cms_content.cms_article_tag;
CHECKSUM TABLE cms_db.cms_article_version, cms_content.cms_article_version;
