SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- 角色表
DROP TABLE IF EXISTS `cms_role`;
CREATE TABLE `cms_role` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(50) NOT NULL COMMENT '角色名称',
  `code` varchar(50) NOT NULL COMMENT '角色标识（admin/editor）',
  `description` varchar(255) DEFAULT NULL COMMENT '描述',
  `status` tinyint DEFAULT 1 COMMENT '状态：1启用 0禁用',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色表';

INSERT INTO `cms_role` VALUES (1, '管理员', 'admin', '拥有所有权限', 1, NOW(), NOW(), 0);
INSERT INTO `cms_role` VALUES (2, '内容审核员', 'editor', '内容审核权限（文章审核、评论审核）', 1, NOW(), NOW(), 0);

-- 部门表
DROP TABLE IF EXISTS `cms_dept`;
CREATE TABLE `cms_dept` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `parent_id` bigint DEFAULT 0 COMMENT '父级ID',
  `name` varchar(50) NOT NULL COMMENT '部门名称',
  `sort` int DEFAULT 0 COMMENT '排序',
  `status` tinyint DEFAULT 1 COMMENT '状态',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='部门表';

INSERT INTO `cms_dept` VALUES (1, 0, '总公司', 1, 1, NOW(), NOW(), 0);
INSERT INTO `cms_dept` VALUES (2, 1, '技术部', 1, 1, NOW(), NOW(), 0);
INSERT INTO `cms_dept` VALUES (3, 1, '运营部', 2, 1, NOW(), NOW(), 0);
INSERT INTO `cms_dept` VALUES (4, 1, '市场部', 3, 1, NOW(), NOW(), 0);

-- 用户表（先建表但不插数据，因为后续表有FK）
DROP TABLE IF EXISTS `cms_user`;
CREATE TABLE `cms_user` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `username` varchar(50) NOT NULL COMMENT '用户名',
  `password` varchar(255) NOT NULL COMMENT '密码（加密后）',
  `nickname` varchar(50) DEFAULT NULL COMMENT '昵称',
  `email` varchar(100) DEFAULT NULL COMMENT '邮箱',
  `role` varchar(20) NOT NULL DEFAULT 'editor' COMMENT '角色',
  `role_id` bigint DEFAULT NULL COMMENT '角色ID',
  `dept_id` bigint DEFAULT NULL COMMENT '部门ID',
  `phone` varchar(20) DEFAULT NULL COMMENT '手机号',
  `last_login_time` datetime DEFAULT NULL COMMENT '最后登录时间',
  `last_login_ip` varchar(50) DEFAULT NULL COMMENT '最后登录IP',
  `gender` tinyint DEFAULT 0 COMMENT '性别：0未知 1男 2女',
  `birthday` date DEFAULT NULL COMMENT '生日',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `avatar` varchar(255) DEFAULT NULL COMMENT '头像URL',
  `status` tinyint(1) NOT NULL DEFAULT 1 COMMENT '状态',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`),
  INDEX `idx_role` (`role`),
  INDEX `fk_user_role` (`role_id`),
  INDEX `fk_user_dept` (`dept_id`),
  CONSTRAINT `fk_user_dept` FOREIGN KEY (`dept_id`) REFERENCES `cms_dept` (`id`) ON DELETE SET NULL ON UPDATE RESTRICT,
  CONSTRAINT `fk_user_role` FOREIGN KEY (`role_id`) REFERENCES `cms_role` (`id`) ON DELETE SET NULL ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- 菜单表
DROP TABLE IF EXISTS `cms_menu`;
CREATE TABLE `cms_menu` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `parent_id` bigint DEFAULT 0 COMMENT '父级ID',
  `name` varchar(50) NOT NULL COMMENT '菜单名称',
  `path` varchar(100) DEFAULT NULL COMMENT '路由路径',
  `component` varchar(100) DEFAULT NULL COMMENT '组件路径',
  `icon` varchar(50) DEFAULT NULL COMMENT '图标',
  `permission` varchar(100) DEFAULT NULL COMMENT '权限标识',
  `type` tinyint NOT NULL COMMENT '类型：0目录 1菜单 2按钮',
  `sort` int DEFAULT 0 COMMENT '排序',
  `status` tinyint DEFAULT 1 COMMENT '状态',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='菜单权限表';

INSERT INTO `cms_menu` VALUES
(1, 0, '数据统计与可视化', NULL, NULL, 'TrendCharts', NULL, 0, 1, 1, NOW(), NOW(), 0),
(2, 1, '仪表盘', '/dashboard', 'dashboard/index', 'Monitor', NULL, 1, 1, 1, NOW(), NOW(), 0),
(3, 1, '访问统计', '/statistics', 'statistics/index', 'TrendCharts', NULL, 1, 2, 1, NOW(), NOW(), 0),
(4, 1, '内容分析', '/contents', 'contents/index', 'Histogram', NULL, 1, 3, 1, NOW(), NOW(), 0),
(5, 0, '系统管理', NULL, NULL, 'Setting', NULL, 0, 2, 1, NOW(), NOW(), 0),
(6, 5, '用户管理', '/users', 'user/index', 'Avatar', 'user:list', 1, 1, 1, NOW(), NOW(), 0),
(7, 5, '菜单管理', '/menus', 'menu/index', 'Menu', 'menu:list', 1, 2, 1, NOW(), NOW(), 0),
(8, 5, '操作日志', '/logs', 'log/index', 'Tickets', 'log:list', 1, 3, 1, NOW(), NOW(), 0),
(9, 0, '内容管理', NULL, NULL, 'Folder', NULL, 0, 3, 1, NOW(), NOW(), 0),
(10, 9, '文章管理', '/articles', 'article/index', 'Document', 'article:list', 1, 1, 1, NOW(), NOW(), 0),
(11, 9, '文章分类管理', '/categories', 'category/index', 'Folder', 'category:list', 1, 2, 1, NOW(), NOW(), 0),
(12, 9, '页面管理', '/pages', 'page/index', 'Edit', 'page:list', 1, 3, 1, NOW(), NOW(), 0),
(13, 9, '附件管理', '/attachments', 'attachment/index', 'Picture', 'attachment:list', 1, 4, 1, NOW(), NOW(), 0),
(14, 0, '个人中心与通知', NULL, NULL, 'User', NULL, 0, 4, 1, NOW(), NOW(), 0),
(15, 14, '个人中心', '/profile', 'profile/index', 'User', 'user:profile', 1, 1, 1, NOW(), NOW(), 0),
(16, 14, '通知中心', '/notifications', 'notification/index', 'Bell', 'notification:list', 1, 2, 1, NOW(), NOW(), 0),
(17, 14, '修改密码', '/password', 'password/index', 'Lock', 'user:password', 1, 3, 1, NOW(), NOW(), 0),
(18, 6, '新增用户', NULL, NULL, NULL, 'user:add', 2, 1, 1, NOW(), NOW(), 0),
(19, 6, '编辑用户', NULL, NULL, NULL, 'user:edit', 2, 2, 1, NOW(), NOW(), 0),
(20, 6, '删除用户', NULL, NULL, NULL, 'user:delete', 2, 3, 1, NOW(), NOW(), 0),
(21, 10, '新增文章', NULL, NULL, NULL, 'article:add', 2, 1, 1, NOW(), NOW(), 0),
(22, 10, '编辑文章', NULL, NULL, NULL, 'article:edit', 2, 2, 1, NOW(), NOW(), 0),
(23, 10, '删除文章', NULL, NULL, NULL, 'article:delete', 2, 3, 1, NOW(), NOW(), 0),
(25, 5, '公告管理', '/announcement', 'announcement/index', 'Notification', 'announcement:list', 1, 1, 1, NOW(), NOW(), 0),
(26, 9, '我的文章', '/my-article', 'my-article/index', 'User', 'my-article:list', 1, 2, 1, NOW(), NOW(), 0),
(27, 9, '评论管理', '/comments', 'comment/index', 'ChatDotSquare', 'comment:list', 1, 5, 1, NOW(), NOW(), 0);

-- 角色菜单关联
DROP TABLE IF EXISTS `cms_role_menu`;
CREATE TABLE `cms_role_menu` (
  `role_id` bigint NOT NULL COMMENT '角色ID',
  `menu_id` bigint NOT NULL COMMENT '菜单ID',
  PRIMARY KEY (`role_id`, `menu_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色菜单关联表';

INSERT INTO `cms_role_menu` VALUES
(1, 1),(1, 2),(1, 3),(1, 4),(1, 5),(1, 6),(1, 7),(1, 8),(1, 9),(1, 10),
(1, 11),(1, 12),(1, 13),(1, 14),(1, 15),(1, 16),(1, 17),(1, 18),(1, 19),(1, 20),
(1, 21),(1, 22),(1, 23),(1, 25),(1, 26),(1, 27),
(2, 1),(2, 2),(2, 3),(2, 4),(2, 9),(2, 10),(2, 12),(2, 13),(2, 14),(2, 15),
(2, 16),(2, 17),(2, 26),(2, 27);

-- 分类表
DROP TABLE IF EXISTS `cms_category`;
CREATE TABLE `cms_category` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `parent_id` bigint DEFAULT 0 COMMENT '父级栏目ID',
  `name` varchar(50) NOT NULL COMMENT '栏目名称',
  `alias` varchar(50) DEFAULT NULL COMMENT '别名',
  `sort` int DEFAULT 0 COMMENT '排序',
  `status` tinyint DEFAULT 1 COMMENT '状态',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文章分类表';

INSERT INTO `cms_category` VALUES (1, 0, '技术文章', 'tech', 1, 1, NOW(), NOW(), 0);
INSERT INTO `cms_category` VALUES (2, 0, '新闻资讯', 'news', 2, 1, NOW(), NOW(), 0);
INSERT INTO `cms_category` VALUES (3, 0, '产品文档', 'docs', 3, 1, NOW(), NOW(), 0);

-- 文章表
DROP TABLE IF EXISTS `cms_article`;
CREATE TABLE `cms_article` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(200) NOT NULL COMMENT '标题',
  `summary` varchar(500) DEFAULT NULL COMMENT '摘要',
  `content` longtext COMMENT '正文（HTML）',
  `content_markdown` text DEFAULT NULL COMMENT 'Markdown原文（Markdown编辑模式下保存的原始文本）',
  `summary_ai` tinyint DEFAULT 0 COMMENT '是否AI生成摘要：0=否 1=是',
  `ai_risk` varchar(20) DEFAULT NULL COMMENT 'AI审核风险等级：LOW/MEDIUM/HIGH',
  `cover` varchar(255) DEFAULT NULL COMMENT '封面图URL',
  `category_id` bigint DEFAULT NULL COMMENT '栏目ID',
  `author_id` bigint DEFAULT NULL COMMENT '作者ID',
  `author_name` varchar(50) DEFAULT NULL COMMENT '作者名',
  `author_avatar` varchar(255) DEFAULT NULL COMMENT '作者头像快照（冗余，避免跨服务 JOIN）',
  `views` int DEFAULT 0 COMMENT '阅读量',
  `likes` int DEFAULT 0 COMMENT '点赞数',
  `favorites` int DEFAULT 0 COMMENT '收藏数',
  `is_top` tinyint DEFAULT 0 COMMENT '是否置顶',
  `status` tinyint DEFAULT 0 COMMENT '状态：0草稿 1发布 2下架',
  `scheduled_publish_time` datetime DEFAULT NULL COMMENT '定时发布时间：NULL=立即发布',
  `publish_time` datetime DEFAULT NULL COMMENT '发布时间',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint DEFAULT 0 COMMENT '逻辑删除',
  `user_top` tinyint DEFAULT 0 COMMENT '个人置顶',
  `auditor_id` bigint DEFAULT NULL COMMENT '最后操作的审核员ID（NULL=未被审核干预）',
  `comment_count` int DEFAULT 0 COMMENT '评论数（冗余字段，由评论数事件同步）',
  `comment_count_synced_at` datetime(3) DEFAULT NULL COMMENT '评论数同步时间（事件消费幂等/防乱序）',
  PRIMARY KEY (`id`),
  INDEX `idx_category_id` (`category_id`),
  INDEX `idx_author_id` (`author_id`),
  INDEX `idx_status` (`status`),
  INDEX `idx_user_top` (`user_top`),
  CONSTRAINT `fk_article_category` FOREIGN KEY (`category_id`) REFERENCES `cms_category` (`id`) ON DELETE SET NULL ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文章表';

-- 点赞记录表
DROP TABLE IF EXISTS `cms_article_like`;
CREATE TABLE `cms_article_like` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `article_id` bigint NOT NULL COMMENT '文章ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_article_user` (`article_id`, `user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文章点赞记录表';

-- 收藏记录表
DROP TABLE IF EXISTS `cms_article_favorite`;
CREATE TABLE `cms_article_favorite` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `article_id` bigint NOT NULL COMMENT '文章ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_article_user` (`article_id`, `user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文章收藏记录表';

-- 访问日志表
DROP TABLE IF EXISTS `cms_access_log`;
CREATE TABLE `cms_access_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `page_url` varchar(255) NOT NULL COMMENT '访问页面URL',
  `article_id` bigint DEFAULT NULL COMMENT '文章ID',
  `ip` varchar(50) DEFAULT NULL COMMENT '访问者IP',
  `user_id` bigint DEFAULT NULL COMMENT '用户ID',
  `access_time` datetime NOT NULL COMMENT '访问时间',
  `referer` varchar(255) DEFAULT NULL COMMENT '来源页面',
  `user_agent` varchar(500) DEFAULT NULL COMMENT '浏览器标识',
  PRIMARY KEY (`id`),
  INDEX `idx_access_time` (`access_time`),
  INDEX `idx_user_id` (`user_id`),
  INDEX `idx_article_id` (`article_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='访问日志表';

-- 公告表
DROP TABLE IF EXISTS `cms_announcement`;
CREATE TABLE `cms_announcement` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(200) NOT NULL COMMENT '公告标题',
  `content` text COMMENT '公告内容',
  `status` tinyint DEFAULT 1 COMMENT '状态',
  `is_top` tinyint DEFAULT 0 COMMENT '是否置顶',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint DEFAULT 0 COMMENT '逻辑删除',
  `is_pushed` tinyint NOT NULL DEFAULT 0 COMMENT '是否已推送',
  PRIMARY KEY (`id`),
  INDEX `idx_status` (`status`),
  INDEX `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='公告表';

-- 系统参数表
DROP TABLE IF EXISTS `cms_config`;
CREATE TABLE `cms_config` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `config_key` varchar(50) NOT NULL COMMENT '参数键',
  `config_value` text COMMENT '参数值',
  `description` varchar(255) DEFAULT NULL COMMENT '描述',
  `status` tinyint DEFAULT 1 COMMENT '状态',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_key` (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统参数表';

-- 通知表
DROP TABLE IF EXISTS `cms_notification`;
CREATE TABLE `cms_notification` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL COMMENT '接收用户ID',
  `article_id` bigint DEFAULT NULL COMMENT '关联文章ID',
  `type` tinyint DEFAULT NULL COMMENT '类型：1系统消息 2评论回复 3文章点赞',
  `title` varchar(100) NOT NULL COMMENT '标题',
  `content` varchar(500) DEFAULT NULL COMMENT '内容',
  `is_read` tinyint NOT NULL DEFAULT 0 COMMENT '是否已读',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `like_count` int DEFAULT 0 COMMENT '点赞数',
  PRIMARY KEY (`id`),
  INDEX `idx_user_id` (`user_id`),
  CONSTRAINT `fk_notification_user` FOREIGN KEY (`user_id`) REFERENCES `cms_user` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='通知表';

-- 评论表
DROP TABLE IF EXISTS `cms_comment`;
CREATE TABLE `cms_comment` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `article_id` bigint NOT NULL COMMENT '文章ID',
  `user_id` bigint NOT NULL COMMENT '评论用户ID',
  `parent_id` bigint DEFAULT NULL COMMENT '父评论ID',
  `reply_to_user_id` bigint DEFAULT NULL COMMENT '被回复的用户ID',
  `content` text NOT NULL COMMENT '评论内容',
  `ai_risk` varchar(20) DEFAULT NULL COMMENT 'AI审核风险等级：LOW/MEDIUM/HIGH',
  `sentiment` int DEFAULT NULL COMMENT 'AI情感分析结果：NULL=未分析 0=中性 1=正面 2=负面',
  `status` tinyint(1) NOT NULL DEFAULT 1 COMMENT '状态：0-禁用，1-正常',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `deleted` tinyint(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `auditor_id` bigint DEFAULT NULL COMMENT '最后操作的审核员ID（NULL=未被审核干预）',
  PRIMARY KEY (`id`),
  INDEX `idx_article_id` (`article_id`),
  INDEX `idx_user_id` (`user_id`),
  INDEX `idx_parent_id` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评论表';

-- 页面表
DROP TABLE IF EXISTS `cms_page`;
CREATE TABLE `cms_page` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(100) NOT NULL COMMENT '页面标题',
  `alias` varchar(50) NOT NULL COMMENT '别名',
  `content` longtext COMMENT '页面内容',
  `template` varchar(50) DEFAULT NULL COMMENT '模板标识',
  `status` tinyint DEFAULT 1 COMMENT '状态',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_alias` (`alias`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='页面表';

-- 附件表
DROP TABLE IF EXISTS `cms_attachment`;
CREATE TABLE `cms_attachment` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(100) NOT NULL COMMENT '原始文件名',
  `url` varchar(255) NOT NULL COMMENT '访问URL',
  `size` bigint DEFAULT NULL COMMENT '文件大小(字节)',
  `type` varchar(20) DEFAULT NULL COMMENT '文件类型',
  `extension` varchar(10) DEFAULT NULL COMMENT '扩展名',
  `user_id` bigint DEFAULT NULL COMMENT '上传用户ID',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  `deleted` tinyint DEFAULT 0 COMMENT '逻辑删除',
  `username` varchar(50) DEFAULT NULL COMMENT '上传者用户名',
  PRIMARY KEY (`id`),
  INDEX `idx_user_id` (`user_id`)
  -- 注意：故意不建到 cms_user 的外键（内容/附件与用户分属不同服务，跨库外键会破坏隔离，见切割方案 §12.1）
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='附件表';

-- 操作日志表
DROP TABLE IF EXISTS `cms_log`;
CREATE TABLE `cms_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint DEFAULT NULL COMMENT '操作用户ID',
  `username` varchar(50) DEFAULT NULL COMMENT '用户名',
  `module` varchar(50) DEFAULT NULL COMMENT '操作模块',
  `operation` varchar(100) DEFAULT NULL COMMENT '操作类型',
  `method` varchar(100) DEFAULT NULL COMMENT '请求方法',
  `params` text COMMENT '请求参数',
  `ip` varchar(50) DEFAULT NULL COMMENT '请求IP',
  `cost_time` int DEFAULT NULL COMMENT '耗时(毫秒)',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  INDEX `idx_user_id` (`user_id`),
  INDEX `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志表';

-- 审核记录表
DROP TABLE IF EXISTS `cms_audit_log`;
CREATE TABLE `cms_audit_log` (
  `event_id` varchar(64) DEFAULT NULL COMMENT '事件ID（消费端幂等键：outbox eventId → AMQP messageId）',
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `target_type` varchar(20) NOT NULL COMMENT '审核目标类型：ARTICLE-文章，COMMENT-评论',
  `target_id` bigint NOT NULL COMMENT '审核目标ID（文章ID或评论ID）',
  `auditor_id` bigint NOT NULL COMMENT '审核员用户ID',
  `auditor_name` varchar(50) DEFAULT NULL COMMENT '审核员用户名（冗余，便于查询）',
  `action` varchar(20) NOT NULL COMMENT '操作类型：OFFLINE-下架，DISABLE-禁用，ENABLE-启用，DELETE-删除',
  `reason` varchar(500) DEFAULT NULL COMMENT '审核原因/备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (`id`),
  INDEX `idx_target` (`target_type`, `target_id`),
  INDEX `idx_auditor` (`auditor_id`)
  UNIQUE KEY `uk_event_id` (`event_id`),
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='审核记录表';

-- 插入管理员用户（密码 BCrypt: admin123）
INSERT INTO `cms_user` VALUES (1, 'admin', '$2a$10$15sYeQr4QLmKry/mhurLvOqmxJIY5k0Cksn2e//IPLbMGlei7L9pu', '管理员', 'admin@cms.com', 'admin', 1, 1, '13800000001', NULL, NULL, 1, '2000-01-01', '系统管理员', 'https://bekish.oss-cn-hangzhou.aliyuncs.com/avatar/2026/03/29/c5b73d0a-5d00-41e8-af86-f2241a35b4cf.webp', 1, NOW(), NOW(), 0);

-- 用户关注表（多对多中间表）
DROP TABLE IF EXISTS `cms_user_follow`;
CREATE TABLE `cms_user_follow` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `follower_id` bigint NOT NULL COMMENT '关注者（粉丝）',
  `followed_id` bigint NOT NULL COMMENT '被关注者（作者）',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '关注时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_follow` (`follower_id`, `followed_id`),
  INDEX `idx_follower` (`follower_id`),
  INDEX `idx_followed` (`followed_id`),
  CONSTRAINT `fk_follow_follower` FOREIGN KEY (`follower_id`) REFERENCES `cms_user` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT,
  CONSTRAINT `fk_follow_followed` FOREIGN KEY (`followed_id`) REFERENCES `cms_user` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户关注表';

-- ----------------------------
-- Table structure for cms_read_history
-- ----------------------------
DROP TABLE IF EXISTS `cms_read_history`;
CREATE TABLE `cms_read_history` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `article_id` bigint NOT NULL COMMENT '文章ID',
  `article_title` varchar(200) DEFAULT NULL COMMENT '文章标题快照（读时快照，避免跨域 JOIN）',
  `article_cover` varchar(255) DEFAULT NULL COMMENT '文章封面快照（读时快照，可为空）',
  `read_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '阅读时间',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_time`(`user_id`, `read_time` DESC) USING BTREE,
  UNIQUE INDEX `uk_user_article_time`(`user_id`, `article_id`, `read_time`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户阅读历史表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cms_report
-- ----------------------------
DROP TABLE IF EXISTS `cms_report`;
CREATE TABLE `cms_report` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `reporter_id` bigint NOT NULL COMMENT '举报人ID',
  `target_type` varchar(20) NOT NULL COMMENT '举报目标类型：ARTICLE / COMMENT',
  `target_id` bigint NOT NULL COMMENT '举报目标ID',
  `reason` varchar(500) NULL COMMENT '举报原因',
  `status` int NULL DEFAULT 0 COMMENT '0=待处理 1=已处理 2=已驳回',
  `handle_result` varchar(500) NULL COMMENT '处理结果备注',
  `handler_id` bigint NULL COMMENT '处理人ID',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '举报时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '处理时间',
  `deleted` int NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_target`(`target_type`, `target_id`) USING BTREE,
  INDEX `idx_reporter`(`reporter_id`) USING BTREE,
  INDEX `idx_status`(`status`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '内容举报表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- 文章系列表
-- ----------------------------
DROP TABLE IF EXISTS `cms_series`;
CREATE TABLE `cms_series` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `author_id` bigint NOT NULL COMMENT '作者ID（创建者）',
  `title` varchar(100) NOT NULL COMMENT '系列名称',
  `description` varchar(500) NULL COMMENT '系列简介',
  `cover` varchar(500) NULL COMMENT '封面图URL',
  `sort` int NULL DEFAULT 0 COMMENT '排序（数值越小越靠前）',
  `article_count` int NULL DEFAULT 0 COMMENT '文章数（冗余字段，增删时同步更新）',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` int NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_author`(`author_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文章系列/专栏表';

-- ----------------------------
-- 系列-文章关联表
-- ----------------------------
DROP TABLE IF EXISTS `cms_series_article`;
CREATE TABLE `cms_series_article` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `series_id` bigint NOT NULL COMMENT '系列ID',
  `article_id` bigint NOT NULL COMMENT '文章ID',
  `sort` int NULL DEFAULT 0 COMMENT '在系列中的排序（数值越小越靠前）',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '添加时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uk_series_article`(`series_id`, `article_id`) COMMENT '防重复添加',
  INDEX `idx_series_id`(`series_id`) USING BTREE,
  INDEX `idx_article_id`(`article_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系列-文章关联表';

-- ----------------------------
-- 标签表
-- ----------------------------
DROP TABLE IF EXISTS `cms_tag`;
CREATE TABLE `cms_tag` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `name` varchar(50) NOT NULL COMMENT '标签名称',
  `article_count` int NULL DEFAULT 0 COMMENT '关联文章数（冗余字段，文章标签增删时同步更新）',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_tag_name`(`name`) COMMENT '标签名唯一'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='标签表';

-- ----------------------------
-- 文章-标签关联表
-- ----------------------------
DROP TABLE IF EXISTS `cms_article_tag`;
CREATE TABLE `cms_article_tag` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `article_id` bigint NOT NULL COMMENT '文章ID',
  `tag_id` bigint NOT NULL COMMENT '标签ID',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_article_tag`(`article_id`, `tag_id`) COMMENT '防重复关联',
  INDEX `idx_article_id`(`article_id`) USING BTREE,
  INDEX `idx_tag_id`(`tag_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文章-标签关联表';

-- 文章版本历史表
DROP TABLE IF EXISTS `cms_article_version`;
CREATE TABLE `cms_article_version` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `article_id` bigint NOT NULL COMMENT '关联的文章ID',
  `title` varchar(200) NOT NULL COMMENT '版本时的标题',
  `content` longtext COMMENT '版本时的正文（HTML）',
  `content_markdown` text COMMENT '版本时的Markdown原文',
  `version` int NOT NULL COMMENT '版本号（从1递增）',
  `change_note` varchar(500) DEFAULT NULL COMMENT '变更备注',
  `create_time` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  INDEX `idx_article_id` (`article_id`),
  INDEX `idx_article_version` (`article_id`, `version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文章版本历史表';

-- ============================================================
-- 事务性发件箱 outbox（阶段 4.2 Step 2b-0）
-- 归属：当前主站（拆剩下的单体）里的交互域/审计域事件发布方
-- 说明：每个服务用自己的 schema 里的同名表；relay 由 cms-common-outbox 提供
-- ============================================================
DROP TABLE IF EXISTS `outbox`;
CREATE TABLE `outbox` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '自增主键（relay 按 id 顺序处理）',
  `event_id` varchar(64) NOT NULL COMMENT '事件唯一 ID（消费端幂等键）',
  `event_type` varchar(64) NOT NULL COMMENT '事件类型，如 COMMENT_COUNT_CHANGED',
  `exchange_name` varchar(128) NOT NULL COMMENT 'RabbitMQ exchange',
  `routing_key` varchar(128) NOT NULL COMMENT 'RabbitMQ 路由键',
  `payload` json NOT NULL COMMENT '事件体（JSON 字符串）',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '0=待投递 1=已投递 2=投递失败（超过重试上限）',
  `retry_count` int NOT NULL DEFAULT 0 COMMENT '已重试次数',
  `next_retry_at` datetime DEFAULT NULL COMMENT '下次可重试时间（NULL=立即）',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `published_at` datetime DEFAULT NULL COMMENT '投递成功时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_event_id` (`event_id`),
  KEY `idx_status_next_retry` (`status`,`next_retry_at`),
  KEY `idx_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='事务性发件箱：业务事务内记录事件，relay 投递 MQ（发布方服务专用）';

-- ============================================================
-- 文章快照读模型（A2，2026-11-16）：交互域私有，由 ARTICLE_SNAPSHOT_CHANGED 事件维护
-- 用途：替代评论模块对 cms_article 的 4 处读依赖（评论列表标题/评论创建校验/审核通知）
-- 说明：拆 interaction-service 后此表随交互域迁到 cms_interaction schema
-- ============================================================
DROP TABLE IF EXISTS `cms_article_snapshot`;
CREATE TABLE `cms_article_snapshot` (
  `article_id` bigint NOT NULL COMMENT '文章ID（与内容域 cms_article.id 对应）',
  `title` varchar(200) NOT NULL DEFAULT '' COMMENT '标题快照',
  `author_id` bigint DEFAULT NULL COMMENT '作者ID快照',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态快照：0草稿 1已发布 2已下架',
  `event_at` bigint NOT NULL DEFAULT 0 COMMENT '最近一次事件时间戳（毫秒）',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '投影更新时间',
  PRIMARY KEY (`article_id`),
  KEY `idx_author` (`author_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文章快照读模型（CQRS；由 ARTICLE_SNAPSHOT_CHANGED 维护）';
SET FOREIGN_KEY_CHECKS = 1;
