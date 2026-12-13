-- ============================================================
-- Step 2b-2：评论数事件 + 阅读历史快照列（阶段 4.2）
-- 1) cms_article.comment_count_synced_at：评论数同步时间（消费端防乱序/幂等）
-- 2) cms_read_history.article_title / article_cover：读时快照（去掉跨域 JOIN）
-- 3) 一次性对账/回填：comment_count 重算为权威值；历史记录补标题/封面
-- ============================================================
USE cms_db;

-- ① 评论数同步时间
ALTER TABLE `cms_article`
    ADD COLUMN `comment_count_synced_at` DATETIME(3) NULL DEFAULT NULL
        COMMENT '评论数同步时间（事件消费幂等/防乱序）' AFTER `comment_count`;

-- ② 阅读历史快照列
ALTER TABLE `cms_read_history`
    ADD COLUMN `article_title` VARCHAR(200) NULL DEFAULT NULL
        COMMENT '文章标题快照（读时快照，避免跨域 JOIN）' AFTER `article_id`,
    ADD COLUMN `article_cover` VARCHAR(255) NULL DEFAULT NULL
        COMMENT '文章封面快照（读时快照，可为空）' AFTER `article_title`;

-- ③ 历史数据回填（阅读历史快照）
UPDATE `cms_read_history` h
    JOIN `cms_article` a ON a.id = h.article_id
SET h.article_title = a.title,
    h.article_cover = a.cover
WHERE h.article_title IS NULL;

-- ④ 评论数对账：以 cms_comment 权威值重算，修正历史漂移
UPDATE `cms_article` a
SET a.comment_count = (
        SELECT COUNT(*)
        FROM `cms_comment` c
        WHERE c.article_id = a.id
          AND c.status = 1
          AND c.deleted = 0
    ),
    a.comment_count_synced_at = NOW(3);
