-- [已废弃] 3G 校验脚本（2026-11-18 使用）；cms_db 旧内容表已删，3G 后不可再执行，保留作历史参考
-- 3G 切换：数据复制一致性校验（cms_db 内容表 → cms_content）
--
-- 执行身份：root（需要跨 schema 读）
-- 执行时机：deploy/migration/20261116_step3_copy_content_data.sql 跑完之后
-- 通过标准：
--   1) 11 张表 src_rows = dst_rows
--   2) CHECKSUM 对应表一致（内容表全部按原样复制，没有额外写入）
--   3) 若某表 CHECKSUM 不一致但行数一致，先确认是否有 3G 期间的写入（理论上已冻结写）

USE cms_db;

-- ============================================================
-- 1) 行数对比
-- ============================================================
SELECT 'cms_article'           AS table_name, (SELECT COUNT(*) FROM cms_db.cms_article)           AS src_rows, (SELECT COUNT(*) FROM cms_content.cms_article)           AS dst_rows
UNION ALL SELECT 'cms_article_tag',      (SELECT COUNT(*) FROM cms_db.cms_article_tag),      (SELECT COUNT(*) FROM cms_content.cms_article_tag)
UNION ALL SELECT 'cms_series',           (SELECT COUNT(*) FROM cms_db.cms_series),           (SELECT COUNT(*) FROM cms_content.cms_series)
UNION ALL SELECT 'cms_series_article',   (SELECT COUNT(*) FROM cms_db.cms_series_article),   (SELECT COUNT(*) FROM cms_content.cms_series_article)
UNION ALL SELECT 'cms_category',         (SELECT COUNT(*) FROM cms_db.cms_category),         (SELECT COUNT(*) FROM cms_content.cms_category)
UNION ALL SELECT 'cms_tag',              (SELECT COUNT(*) FROM cms_db.cms_tag),              (SELECT COUNT(*) FROM cms_content.cms_tag)
UNION ALL SELECT 'cms_page',             (SELECT COUNT(*) FROM cms_db.cms_page),             (SELECT COUNT(*) FROM cms_content.cms_page)
UNION ALL SELECT 'cms_attachment',       (SELECT COUNT(*) FROM cms_db.cms_attachment),       (SELECT COUNT(*) FROM cms_content.cms_attachment)
UNION ALL SELECT 'cms_article_version',  (SELECT COUNT(*) FROM cms_db.cms_article_version),  (SELECT COUNT(*) FROM cms_content.cms_article_version)
UNION ALL SELECT 'cms_article_like',     (SELECT COUNT(*) FROM cms_db.cms_article_like),     (SELECT COUNT(*) FROM cms_content.cms_article_like)
UNION ALL SELECT 'cms_article_favorite', (SELECT COUNT(*) FROM cms_db.cms_article_favorite), (SELECT COUNT(*) FROM cms_content.cms_article_favorite);

-- ============================================================
-- 2) CHECKSUM 对比（同一张表在两个 schema 下的校验和）
--    输出每张表两行（cms_db / cms_content），对应值必须相同
-- ============================================================
CHECKSUM TABLE
    cms_db.cms_article,            cms_content.cms_article,
    cms_db.cms_article_tag,        cms_content.cms_article_tag,
    cms_db.cms_series,             cms_content.cms_series,
    cms_db.cms_series_article,     cms_content.cms_series_article,
    cms_db.cms_category,           cms_content.cms_category,
    cms_db.cms_tag,                cms_content.cms_tag,
    cms_db.cms_page,               cms_content.cms_page,
    cms_db.cms_attachment,         cms_content.cms_attachment,
    cms_db.cms_article_version,    cms_content.cms_article_version,
    cms_db.cms_article_like,       cms_content.cms_article_like,
    cms_db.cms_article_favorite,   cms_content.cms_article_favorite;

-- ============================================================
-- 3) 关键业务一致性（可选人工抽查）
-- ============================================================
SELECT CONCAT('文章数（未删）: ', COUNT(*)) AS check_item FROM cms_content.cms_article WHERE deleted = 0;
SELECT CONCAT('已发布文章: ', COUNT(*))      AS check_item FROM cms_content.cms_article WHERE deleted = 0 AND status = 1;
SELECT CONCAT('视图总量: ', COALESCE(SUM(views), 0)) AS check_item FROM cms_content.cms_article WHERE deleted = 0;

-- ============================================================
-- 4) 3F 测试产物清理确认（应为 0）
--    id >= 34 是 3F 期间在内容域创建/软删的测试文章；重跑复制后应全部消失
-- ============================================================
SELECT CONCAT('残留测试文章(34~40): ', COUNT(*)) AS check_item FROM cms_content.cms_article WHERE id BETWEEN 34 AND 40;
