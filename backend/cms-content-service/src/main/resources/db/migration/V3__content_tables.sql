-- ============================================================
-- V3：内容域 11 张表迁入 cms_content（Step 3，2026-11-16）
--
-- 来源：迁移前从 cms_db 用 mysqldump --no-data 生成（保留列注释/索引/自增/排序规则）
-- 处理：
--   · 已删除两条跨域外键（Step 2a 完成：cms_article→cms_user、cms_attachment→cms_user）
--   · 保留域内外键 fk_article_category（cms_article → cms_category）
--   · 表顺序：父表（category/tag/series/page）在前，article 在后
--   · AUTO_INCREMENT 值沿用源库当前值；数据复制后 InnoDB 会按最大 id 自动校正
--
-- 数据复制不在 Flyway 里做（跨 schema 需要 root，服务账号只有 cms_content 权限）：
--   见 deploy/migration/20261116_step3_copy_content_data.sql
-- ============================================================
CREATE TABLE `cms_category` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `parent_id` bigint DEFAULT '0' COMMENT '父级栏目ID',
  `name` varchar(50) NOT NULL COMMENT '栏目名称',
  `alias` varchar(50) DEFAULT NULL COMMENT '别名',
  `description` varchar(255) DEFAULT NULL COMMENT '描述',
  `sort` int DEFAULT '0' COMMENT '排序',
  `status` tinyint DEFAULT '1' COMMENT '状态',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='栏目表';
CREATE TABLE `cms_tag` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '标签ID',
  `name` varchar(50) NOT NULL COMMENT '标签名称',
  `article_count` int DEFAULT '0' COMMENT '关联文章数',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_name` (`name`)
) ENGINE=InnoDB AUTO_INCREMENT=33 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='标签表';
CREATE TABLE `cms_series` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `author_id` bigint NOT NULL COMMENT '作者ID（创建者）',
  `title` varchar(100) NOT NULL COMMENT '系列名称',
  `description` varchar(500) DEFAULT NULL COMMENT '系列简介',
  `cover` varchar(500) DEFAULT NULL COMMENT '封面图URL',
  `sort` int DEFAULT '0' COMMENT '排序（数值越小越靠前）',
  `article_count` int DEFAULT '0' COMMENT '文章数（冗余字段，增删时同步更新）',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` int DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`) USING BTREE,
  KEY `idx_author` (`author_id`) USING BTREE
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='文章系列/专栏表';
CREATE TABLE `cms_page` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(100) NOT NULL COMMENT '页面标题',
  `alias` varchar(50) NOT NULL COMMENT '别名',
  `content` longtext COMMENT '页面内容',
  `template` varchar(50) DEFAULT NULL COMMENT '模板标识',
  `status` tinyint DEFAULT '1' COMMENT '状态',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint DEFAULT '0' COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_alias` (`alias`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='页面表';
CREATE TABLE `cms_article` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(200) NOT NULL COMMENT '标题',
  `summary` varchar(500) DEFAULT NULL COMMENT '摘要',
  `summary_ai` tinyint DEFAULT '0' COMMENT '是否AI生成摘要：0=否 1=是',
  `content` longtext COMMENT '正文',
  `content_markdown` text COMMENT 'Markdown原文（Markdown编辑模式下保存的原始文本）',
  `ai_risk` varchar(20) DEFAULT NULL COMMENT 'AI审核风险等级：LOW/MEDIUM/HIGH',
  `cover` varchar(255) DEFAULT NULL COMMENT '封面图URL',
  `category_id` bigint DEFAULT NULL COMMENT '栏目ID',
  `author_id` bigint DEFAULT NULL COMMENT '作者ID',
  `author_name` varchar(50) DEFAULT NULL COMMENT '作者名',
  `author_avatar` varchar(255) DEFAULT NULL COMMENT '作者头像快照（冗余，避免跨服务 JOIN）',
  `views` int DEFAULT '0' COMMENT '阅读量',
  `likes` int DEFAULT '0' COMMENT '点赞数',
  `favorites` int DEFAULT '0' COMMENT '收藏数',
  `is_top` tinyint DEFAULT '0' COMMENT '是否置顶',
  `status` tinyint DEFAULT '0' COMMENT '状态：0草稿 1发布 2下架',
  `scheduled_publish_time` datetime DEFAULT NULL COMMENT '定时发布时间：NULL=立即发布',
  `publish_time` datetime DEFAULT NULL COMMENT '发布时间',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint DEFAULT '0' COMMENT '逻辑删除',
  `user_top` tinyint DEFAULT '0' COMMENT '个人置顶（用户自己）',
  `auditor_id` bigint DEFAULT NULL COMMENT '最后操作的审核员ID（NULL=未被审核干预）',
  `comment_count` int DEFAULT '0' COMMENT '评论数（冗余字段，评论增删时同步更新）',
  `comment_count_synced_at` datetime(3) DEFAULT NULL COMMENT '评论数同步时间（事件消费幂等/防乱序）',
  PRIMARY KEY (`id`),
  KEY `idx_category_id` (`category_id`),
  KEY `idx_author_id` (`author_id`),
  KEY `idx_status` (`status`),
  KEY `idx_user_top` (`user_top`),
  CONSTRAINT `fk_article_category` FOREIGN KEY (`category_id`) REFERENCES `cms_category` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=34 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='文章表';
CREATE TABLE `cms_article_tag` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `article_id` bigint NOT NULL COMMENT '文章ID',
  `tag_id` bigint NOT NULL COMMENT '标签ID',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_article_tag` (`article_id`,`tag_id`),
  KEY `idx_tag_id` (`tag_id`),
  KEY `idx_article_id` (`article_id`)
) ENGINE=InnoDB AUTO_INCREMENT=67 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='文章标签关联表';
CREATE TABLE `cms_series_article` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `series_id` bigint NOT NULL COMMENT '系列ID',
  `article_id` bigint NOT NULL COMMENT '文章ID',
  `sort` int DEFAULT '0' COMMENT '在系列中的排序（数值越小越靠前）',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '添加时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uk_series_article` (`series_id`,`article_id`) COMMENT '防重复添加',
  KEY `idx_series_id` (`series_id`) USING BTREE,
  KEY `idx_article_id` (`article_id`) USING BTREE
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系列-文章关联表';
CREATE TABLE `cms_article_version` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `article_id` bigint NOT NULL COMMENT '文章ID',
  `title` varchar(200) NOT NULL COMMENT '版本时的标题',
  `content` longtext COMMENT '版本时的正文HTML',
  `content_markdown` text COMMENT '版本时的Markdown原文',
  `version` int NOT NULL DEFAULT '1' COMMENT '版本号（从1递增）',
  `change_note` varchar(200) DEFAULT NULL COMMENT '变更备注（自动保存/手动保存/发布等）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_article_version` (`article_id`,`version`)
) ENGINE=InnoDB AUTO_INCREMENT=49 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='文章版本历史表';
CREATE TABLE `cms_article_like` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `article_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_article_user` (`article_id`,`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=41 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE `cms_article_favorite` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `article_id` bigint NOT NULL COMMENT '文章ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_article_user` (`article_id`,`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='文章收藏记录表';
CREATE TABLE `cms_attachment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL COMMENT '原始文件名',
  `url` varchar(255) NOT NULL COMMENT '访问URL',
  `size` bigint DEFAULT NULL COMMENT '文件大小(字节)',
  `type` varchar(20) DEFAULT NULL COMMENT '文件类型(image/video/file)',
  `extension` varchar(10) DEFAULT NULL COMMENT '扩展名',
  `user_id` bigint DEFAULT NULL COMMENT '上传用户ID',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `deleted` tinyint DEFAULT '0' COMMENT '逻辑删除',
  `username` varchar(50) DEFAULT NULL COMMENT '上传者用户名',
  PRIMARY KEY (`id`),
  KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='附件表';
