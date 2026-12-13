/*
 Navicat Premium Dump SQL

 Source Server         : cat
 Source Server Type    : MySQL
 Source Server Version : 80043 (8.0.43)
 Source Host           : localhost:3306
 Source Schema         : cms_db

 Target Server Type    : MySQL
 Target Server Version : 80043 (8.0.43)
 File Encoding         : 65001

 Date: 20/05/2026 18:19:40
*/

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for cms_access_log
-- ----------------------------
DROP TABLE IF EXISTS `cms_access_log`;
CREATE TABLE `cms_access_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `page_url` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '访问页面URL',
  `article_id` bigint NULL DEFAULT NULL COMMENT '文章ID（如果是文章详情页访问）',
  `ip` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '访问者IP',
  `user_id` bigint NULL DEFAULT NULL COMMENT '用户ID（未登录为NULL）',
  `access_time` datetime NOT NULL COMMENT '访问时间',
  `referer` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '来源页面',
  `user_agent` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '浏览器标识',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_access_time`(`access_time` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_article_id`(`article_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 82 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '访问日志表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of cms_access_log
-- ----------------------------
INSERT INTO `cms_access_log` VALUES (1, '/article/5', 5, '192.168.1.100', 1, '2026-04-16 10:15:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (2, '/article/5', 5, '192.168.1.101', 1, '2026-04-16 14:30:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (3, '/article/5', 5, '192.168.1.102', 2, '2026-04-17 09:45:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (4, '/article/5', 5, '192.168.1.100', 2, '2026-04-17 16:20:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (5, '/article/5', 5, '192.168.1.103', 1, '2026-04-18 11:00:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (6, '/article/5', 5, '192.168.1.101', NULL, '2026-04-18 15:10:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (7, '/article/5', 5, '192.168.1.104', NULL, '2026-04-19 08:30:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (8, '/article/5', 5, '192.168.1.100', NULL, '2026-04-19 12:40:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (9, '/article/5', 5, '192.168.1.102', NULL, '2026-04-19 18:20:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (10, '/article/5', 5, '192.168.1.105', NULL, '2026-04-20 10:00:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (11, '/article/5', 5, '192.168.1.101', NULL, '2026-04-20 14:30:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (12, '/article/5', 5, '192.168.1.103', NULL, '2026-04-21 09:15:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (13, '/article/5', 5, '192.168.1.100', NULL, '2026-04-21 13:50:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (14, '/article/5', 5, '192.168.1.102', NULL, '2026-04-21 17:10:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (15, '/article/5', 5, '192.168.1.106', NULL, '2026-04-22 10:25:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (16, '/article/5', 5, '192.168.1.104', NULL, '2026-04-22 15:45:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (17, '/article/5', 5, '192.168.1.100', NULL, '2026-04-16 10:15:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (18, '/article/5', 5, '192.168.1.101', NULL, '2026-04-16 14:30:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (19, '/article/5', 5, '192.168.1.102', NULL, '2026-04-17 09:45:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (20, '/article/5', 5, '192.168.1.100', NULL, '2026-04-17 16:20:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (21, '/article/5', 5, '192.168.1.103', NULL, '2026-04-18 11:00:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (22, '/article/5', 5, '192.168.1.101', NULL, '2026-04-18 15:10:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (23, '/article/5', 5, '192.168.1.104', NULL, '2026-04-19 08:30:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (24, '/article/5', 5, '192.168.1.100', NULL, '2026-04-19 12:40:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (25, '/article/5', 5, '192.168.1.102', NULL, '2026-04-19 18:20:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (26, '/article/5', 5, '192.168.1.105', NULL, '2026-04-20 10:00:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (27, '/article/5', 5, '192.168.1.101', NULL, '2026-04-20 14:30:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (28, '/article/5', 5, '192.168.1.103', NULL, '2026-04-21 09:15:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (29, '/article/5', 5, '192.168.1.100', NULL, '2026-04-21 13:50:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (30, '/article/5', 5, '192.168.1.102', NULL, '2026-04-21 17:10:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (31, '/article/5', 5, '192.168.1.106', NULL, '2026-04-22 10:25:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (32, '/article/5', 5, '192.168.1.104', NULL, '2026-04-22 15:45:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (33, '/article/5', 5, '192.168.1.100', NULL, '2026-04-16 10:15:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (34, '/article/5', 5, '192.168.1.101', NULL, '2026-04-16 14:30:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (35, '/article/5', 5, '192.168.1.102', NULL, '2026-04-17 09:45:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (36, '/article/5', 5, '192.168.1.100', NULL, '2026-04-17 16:20:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (37, '/article/5', 5, '192.168.1.103', NULL, '2026-04-18 11:00:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (38, '/article/5', 5, '192.168.1.101', NULL, '2026-04-18 15:10:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (39, '/article/5', 5, '192.168.1.104', NULL, '2026-04-19 08:30:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (40, '/article/5', 5, '192.168.1.100', NULL, '2026-04-19 12:40:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (41, '/article/5', 5, '192.168.1.102', NULL, '2026-04-19 18:20:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (42, '/article/5', 5, '192.168.1.105', NULL, '2026-04-20 10:00:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (43, '/article/5', 5, '192.168.1.101', NULL, '2026-04-20 14:30:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (44, '/article/5', 5, '192.168.1.103', NULL, '2026-04-21 09:15:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (45, '/article/5', 5, '192.168.1.100', NULL, '2026-04-21 13:50:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (46, '/article/5', 5, '192.168.1.102', NULL, '2026-04-21 17:10:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (47, '/article/5', 5, '192.168.1.106', NULL, '2026-04-22 10:25:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (48, '/article/5', 5, '192.168.1.104', NULL, '2026-04-22 15:45:00', NULL, NULL);
INSERT INTO `cms_access_log` VALUES (49, '/article/5', 5, '0:0:0:0:0:0:0:1', 2, '2026-04-22 21:19:58', 'http://localhost:5173/articles', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/147.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (50, '/article/1', 1, '0:0:0:0:0:0:0:1', 2, '2026-04-23 18:57:40', 'http://localhost:5173/articles', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/147.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (51, '/article/1', 1, '0:0:0:0:0:0:0:1', 2, '2026-04-23 18:57:47', 'http://localhost:5173/articles', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/147.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (52, '/article/1', 1, '0:0:0:0:0:0:0:1', 2, '2026-04-23 18:57:49', 'http://localhost:5173/articles', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/147.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (53, '/article/5', 5, '0:0:0:0:0:0:0:1', 2, '2026-04-23 18:57:50', 'http://localhost:5173/articles', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/147.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (54, '/article/2', 2, '0:0:0:0:0:0:0:1', 2, '2026-04-23 18:57:51', 'http://localhost:5173/articles', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/147.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (55, '/article/3', 3, '0:0:0:0:0:0:0:1', 2, '2026-04-23 18:57:53', 'http://localhost:5173/articles', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/147.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (56, '/article/4', 4, '0:0:0:0:0:0:0:1', 2, '2026-04-23 18:57:54', 'http://localhost:5173/articles', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/147.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (57, '/article/1', 1, '0:0:0:0:0:0:0:1', 1, '2026-04-24 12:46:04', 'http://localhost:5173/articles', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/147.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (58, '/article/1', 1, '0:0:0:0:0:0:0:1', 1, '2026-05-19 21:12:10', 'http://localhost:5173/articles', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (59, '/article/1', 1, '0:0:0:0:0:0:0:1', 1, '2026-05-19 21:12:14', 'http://localhost:5173/articles', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (60, '/article/1', 1, '0:0:0:0:0:0:0:1', 1, '2026-05-19 21:25:47', 'http://localhost:5173/articles', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (61, '/article/1', 1, '0:0:0:0:0:0:0:1', 1, '2026-05-19 21:25:50', 'http://localhost:5173/articles', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (62, '/article/1', 1, '0:0:0:0:0:0:0:1', 1, '2026-05-20 11:02:30', 'http://localhost:5173/articles', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (63, '/article/1', 1, '0:0:0:0:0:0:0:1', 2, '2026-05-20 12:28:27', 'http://localhost:5173/articles', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (64, '/article/1', 1, '0:0:0:0:0:0:0:1', 1, '2026-05-20 15:09:54', 'http://localhost:5173/article/1', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (65, '/article/1', 1, '0:0:0:0:0:0:0:1', 1, '2026-05-20 15:15:37', 'http://localhost:5173/article/1', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (66, '/article/1', 1, '0:0:0:0:0:0:0:1', 1, '2026-05-20 15:15:40', 'http://localhost:5173/article/1', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (67, '/article/1', 1, '0:0:0:0:0:0:0:1', 1, '2026-05-20 15:16:45', 'http://localhost:5173/article/1', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (68, '/article/1', 1, '0:0:0:0:0:0:0:1', 1, '2026-05-20 15:17:30', 'http://localhost:5173/article/1', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (69, '/article/1', 1, '0:0:0:0:0:0:0:1', 1, '2026-05-20 15:17:34', 'http://localhost:5173/article/1', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (70, '/article/1', 1, '0:0:0:0:0:0:0:1', 1, '2026-05-20 15:21:06', 'http://localhost:5173/articles', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (71, '/article/1', 1, '0:0:0:0:0:0:0:1', 1, '2026-05-20 15:21:10', 'http://localhost:5173/article/1', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (72, '/article/2', 2, '0:0:0:0:0:0:0:1', 1, '2026-05-20 15:21:25', 'http://localhost:5173/article/2', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (73, '/article/1', 1, '0:0:0:0:0:0:0:1', 1, '2026-05-20 15:54:09', 'http://localhost:5173/article/1', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (74, '/article/1', 1, '0:0:0:0:0:0:0:1', 1, '2026-05-20 15:54:16', 'http://localhost:5173/article/1', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (75, '/article/5', 5, '0:0:0:0:0:0:0:1', 1, '2026-05-20 17:16:44', 'http://localhost:5173/article/5', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (76, '/article/5', 5, '0:0:0:0:0:0:0:1', 1, '2026-05-20 17:21:40', 'http://localhost:5173/article/5', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (77, '/article/1', 1, '0:0:0:0:0:0:0:1', 1, '2026-05-20 18:11:15', 'http://localhost:5173/article/1', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (78, '/article/2', 2, '0:0:0:0:0:0:0:1', 1, '2026-05-20 18:11:21', 'http://localhost:5173/article/2', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (79, '/article/3', 3, '0:0:0:0:0:0:0:1', 1, '2026-05-20 18:11:30', 'http://localhost:5173/article/3', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (80, '/article/4', 4, '0:0:0:0:0:0:0:1', 1, '2026-05-20 18:11:34', 'http://localhost:5173/article/4', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');
INSERT INTO `cms_access_log` VALUES (81, '/article/5', 5, '0:0:0:0:0:0:0:1', 1, '2026-05-20 18:11:41', 'http://localhost:5173/article/5', 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/148.0.0.0 Safari/537.36');

-- ----------------------------
-- Table structure for cms_announcement
-- ----------------------------
DROP TABLE IF EXISTS `cms_announcement`;
CREATE TABLE `cms_announcement`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '公告标题',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '公告内容',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态：0禁用 1启用',
  `is_top` tinyint NULL DEFAULT 0 COMMENT '是否置顶：0否 1是',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除',
  `is_pushed` tinyint NOT NULL DEFAULT 0 COMMENT '是否已推送：0未推送 1已推送',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '公告表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of cms_announcement
-- ----------------------------
INSERT INTO `cms_announcement` VALUES (2, 'test', '<p>test</p>', 1, 0, '2026-04-20 13:32:22', '2026-05-20 15:53:46', 0, 1);

-- ----------------------------
-- Table structure for cms_article
-- ----------------------------
DROP TABLE IF EXISTS `cms_article`;
CREATE TABLE `cms_article`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '标题',
  `summary` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '摘要',
  `summary_ai` tinyint NULL DEFAULT 0 COMMENT '是否AI生成摘要：0=否 1=是',
  `content` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '正文',
  `content_markdown` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT 'Markdown原文（Markdown编辑模式下保存的原始文本，富文本模式下为NULL）',
  `ai_risk` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'AI审核风险等级：LOW/MEDIUM/HIGH',
  `cover` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '封面图URL',
  `category_id` bigint NULL DEFAULT NULL COMMENT '栏目ID',
  `author_id` bigint NULL DEFAULT NULL COMMENT '作者ID',
  `author_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '作者名',
  `author_avatar` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '作者头像快照（冗余，避免跨服务 JOIN）',
  `views` int NULL DEFAULT 0 COMMENT '阅读量',
  `likes` int NULL DEFAULT 0 COMMENT '点赞数',
  `favorites` int NULL DEFAULT 0 COMMENT '收藏数',
  `is_top` tinyint NULL DEFAULT 0 COMMENT '是否置顶',
  `status` tinyint NULL DEFAULT 0 COMMENT '状态：0草稿 1发布 2下架',
  `scheduled_publish_time` datetime NULL DEFAULT NULL COMMENT '定时发布时间：NULL=立即发布，非NULL=到时间后由定时任务自动发布',
  `publish_time` datetime NULL DEFAULT NULL COMMENT '发布时间',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除',
  `user_top` tinyint NULL DEFAULT 0 COMMENT '个人置顶（用户自己）',
  `auditor_id` bigint NULL DEFAULT NULL COMMENT '最后操作的审核员ID（NULL=未被审核干预）',
  `comment_count` int NULL DEFAULT 0 COMMENT '评论数（冗余字段，评论增删时同步更新，避免列表查询时子查询 COUNT 带来性能开销）',
  `comment_count_synced_at` datetime(3) NULL DEFAULT NULL COMMENT '评论数同步时间（事件消费幂等/防乱序）',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_category_id`(`category_id` ASC) USING BTREE,
  INDEX `idx_author_id`(`author_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE,
  INDEX `idx_user_top`(`user_top` ASC) USING BTREE,
    CONSTRAINT `fk_article_category` FOREIGN KEY (`category_id`) REFERENCES `cms_category` (`id`) ON DELETE SET NULL ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 6 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文章表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of cms_article
-- ----------------------------
INSERT INTO `cms_article` VALUES (1, 'CMS系统正式上线', '欢迎使用CMS后台管理系统，本系统提供了完善的内容管理功能。', '<p>本系统基于Spring Boot + Vue 3开发，支持动态菜单、权限控制、文章管理等功能。</p>', 'https://bekish.oss-cn-hangzhou.aliyuncs.com/u%3D2250850485%2C619280844%26fm%3D3074%26app%3D3074%26f%3DPNG.png', 1, 1, '管理员', 156, 11, 0, 1, 1, '2026-04-04 18:51:12', '2026-04-04 18:51:12', '2026-05-20 18:11:15', 0, 1);
INSERT INTO `cms_article` VALUES (2, '如何使用富文本编辑器', '本文介绍如何在文章管理中使用富文本编辑器。', '<p>Quill编辑器功能强大，支持图片上传、文字排版等操作。</p>', 'https://bekish.oss-cn-hangzhou.aliyuncs.com/u%3D2250850485%2C619280844%26fm%3D3074%26app%3D3074%26f%3DPNG.png', 1, 1, '管理员', 61, 1, 0, 0, 1, '2026-04-04 18:51:12', '2026-04-04 18:51:12', '2026-05-20 18:11:20', 0, 1);
INSERT INTO `cms_article` VALUES (3, '系统权限配置说明', '管理员可以配置角色和菜单权限，实现精细化控制。', '<p>请进入系统管理 -> 角色管理，为角色分配菜单权限。</p>', 'https://bekish.oss-cn-hangzhou.aliyuncs.com/u%3D2250850485%2C619280844%26fm%3D3074%26app%3D3074%26f%3DPNG.png', 1, 1, '管理员', 34, 0, 0, 0, 1, '2026-04-04 18:51:12', '2026-04-04 18:51:12', '2026-05-20 18:11:29', 0, 0);
INSERT INTO `cms_article` VALUES (4, '文章管理功能介绍', '支持文章增删改查、分类筛选、置顶、发布/下架等操作。', '<p>您可以在文章列表中快速搜索，也可以编辑文章内容。</p>', 'https://bekish.oss-cn-hangzhou.aliyuncs.com/u%3D2250850485%2C619280844%26fm%3D3074%26app%3D3074%26f%3DPNG.png', 1, 1, '管理员', 92, 0, 0, 0, 1, '2026-04-04 18:51:12', '2026-04-04 18:51:12', '2026-05-20 18:11:33', 0, 0);
INSERT INTO `cms_article` VALUES (5, 'test', 'Test', '<p>11111111</p>', 'https://bekish.oss-cn-hangzhou.aliyuncs.com/u%3D2250850485%2C619280844%26fm%3D3074%26app%3D3074%26f%3DPNG.png', 2, 2, 'test', 19, 2, 0, 0, 1, '2026-04-22 18:40:44', '2026-04-22 18:40:47', '2026-05-20 18:11:40', 0, 0);

-- ----------------------------
-- Table structure for cms_article_like
-- ----------------------------
DROP TABLE IF EXISTS `cms_article_like`;
CREATE TABLE `cms_article_like`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `article_id` bigint NOT NULL COMMENT '文章ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_article_user`(`article_id` ASC, `user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文章点赞记录表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of cms_article_like
-- ----------------------------
INSERT INTO `cms_article_like` VALUES (1, 2, 1, '2026-05-20 13:45:50');
INSERT INTO `cms_article_like` VALUES (2, 5, 1, '2026-05-20 13:46:20');
INSERT INTO `cms_article_like` VALUES (3, 1, 1, '2026-05-20 15:21:17');

-- ----------------------------
-- Table structure for cms_article_favorite
-- ----------------------------
DROP TABLE IF EXISTS `cms_article_favorite`;
CREATE TABLE `cms_article_favorite`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `article_id` bigint NOT NULL COMMENT '文章ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_article_user`(`article_id` ASC, `user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文章收藏记录表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cms_comment_like
-- ----------------------------
DROP TABLE IF EXISTS `cms_comment_like`;
CREATE TABLE `cms_comment_like`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `comment_id` bigint NOT NULL COMMENT '评论ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '点赞时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_comment_user`(`comment_id` ASC, `user_id` ASC) USING BTREE COMMENT '防重复点赞+加速toggle查询'
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '评论点赞记录表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cms_attachment
-- ----------------------------
DROP TABLE IF EXISTS `cms_attachment`;
CREATE TABLE `cms_attachment`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '原始文件名',
  `url` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '访问URL',
  `size` bigint NULL DEFAULT NULL COMMENT '文件大小(字节)',
  `type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '文件类型(image/video/file)',
  `extension` varchar(10) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '扩展名',
  `user_id` bigint NULL DEFAULT NULL COMMENT '上传用户ID',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除',
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '上传者用户名',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  -- 注意：故意不建到 cms_user 的外键（附件与用户分属不同服务，跨库外键破坏隔离）
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '附件表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of cms_attachment
-- ----------------------------

-- ----------------------------
-- Table structure for cms_category
-- ----------------------------
DROP TABLE IF EXISTS `cms_category`;
CREATE TABLE `cms_category`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `parent_id` bigint NULL DEFAULT 0 COMMENT '父级栏目ID',
  `name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '栏目名称',
  `alias` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '别名',
  `description` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '描述',
  `sort` int NULL DEFAULT 0 COMMENT '排序',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '栏目表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of cms_category
-- ----------------------------
INSERT INTO `cms_category` VALUES (1, 0, '新闻动态', 'news', '公司新闻', 1, 1, '2026-03-29 14:10:15', '2026-03-29 14:10:15', 0);
INSERT INTO `cms_category` VALUES (2, 0, '产品中心', 'product', '产品介绍', 2, 1, '2026-03-29 14:10:15', '2026-03-29 14:10:15', 0);
INSERT INTO `cms_category` VALUES (3, 0, '技术支持', 'support', '技术支持文章', 3, 1, '2026-03-29 14:10:15', '2026-03-29 14:10:15', 0);
INSERT INTO `cms_category` VALUES (4, 1, '新闻热点', 'test', 'test', 1, 1, '2026-04-12 17:34:40', '2026-04-12 17:34:40', 0);

-- ----------------------------
-- Table structure for cms_comment
-- ----------------------------
DROP TABLE IF EXISTS `cms_comment`;
CREATE TABLE `cms_comment`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `article_id` bigint NOT NULL COMMENT '文章ID',
  `user_id` bigint NOT NULL COMMENT '评论用户ID',
  `parent_id` bigint NULL DEFAULT NULL COMMENT '父评论ID，NULL表示一级评论',
  `reply_to_user_id` bigint NULL DEFAULT NULL COMMENT '被回复的用户ID',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '评论内容',
  `ai_risk` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'AI审核风险等级：LOW/MEDIUM/HIGH（异步AI审核后写入，NULL表示未审核）',
  `sentiment` int NULL DEFAULT NULL COMMENT 'AI情感分析结果：NULL=未分析 0=中性 1=正面 2=负面',
  `status` tinyint(1) NOT NULL DEFAULT 1 COMMENT '状态：0-禁用，1-正常',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `deleted` tinyint(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
  `auditor_id` bigint NULL DEFAULT NULL COMMENT '最后操作的审核员ID（NULL=未被审核干预）',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_article_id`(`article_id` ASC) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_parent_id`(`parent_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '评论表' ROW_FORMAT = DYNAMIC;

-- ----------------------------
-- Records of cms_comment
-- ----------------------------
INSERT INTO `cms_comment` VALUES (1, 5, 1, NULL, NULL, '111111111', 1, '2026-05-20 17:21:46', 0);
INSERT INTO `cms_comment` VALUES (2, 5, 1, 1, 1, '11', 1, '2026-05-20 17:21:56', 0);

-- ----------------------------
-- Table structure for cms_config
-- ----------------------------
DROP TABLE IF EXISTS `cms_config`;
CREATE TABLE `cms_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `config_key` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '参数键',
  `config_value` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '参数值',
  `description` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '描述',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_key`(`config_key` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系统参数表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of cms_config
-- ----------------------------
INSERT INTO `cms_config` VALUES (1, 'site_name', 'CMS 管理系统', '网站名称', 1, '2026-03-29 14:10:06', '2026-03-29 14:10:06');
INSERT INTO `cms_config` VALUES (2, 'site_logo', '/logo.png', '网站Logo', 1, '2026-03-29 14:10:06', '2026-03-29 14:10:06');
INSERT INTO `cms_config` VALUES (3, 'copyright', '© 2025 CMS', '版权信息', 1, '2026-03-29 14:10:06', '2026-03-29 14:10:06');
INSERT INTO `cms_config` VALUES (4, 'default_avatar', '/default-avatar.png', '默认头像', 1, '2026-03-29 14:10:06', '2026-03-29 14:10:06');

-- ----------------------------
-- Table structure for cms_dept
-- ----------------------------
DROP TABLE IF EXISTS `cms_dept`;
CREATE TABLE `cms_dept`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `parent_id` bigint NULL DEFAULT 0 COMMENT '父级ID',
  `name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '部门名称',
  `sort` int NULL DEFAULT 0 COMMENT '排序',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '部门表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of cms_dept
-- ----------------------------
INSERT INTO `cms_dept` VALUES (1, 0, '总公司', 1, 1, '2026-03-29 14:09:45', '2026-03-29 14:09:45', 0);
INSERT INTO `cms_dept` VALUES (2, 1, '技术部', 1, 1, '2026-03-29 14:09:45', '2026-03-29 14:09:45', 0);
INSERT INTO `cms_dept` VALUES (3, 1, '运营部', 2, 1, '2026-03-29 14:09:45', '2026-03-29 14:09:45', 0);
INSERT INTO `cms_dept` VALUES (4, 1, '市场部', 3, 1, '2026-03-29 14:09:45', '2026-03-29 14:09:45', 0);

-- ----------------------------
-- Table structure for cms_log
-- ----------------------------
DROP TABLE IF EXISTS `cms_log`;
CREATE TABLE `cms_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NULL DEFAULT NULL COMMENT '操作用户ID',
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '用户名',
  `module` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作模块',
  `operation` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作类型',
  `method` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '请求方法',
  `params` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '请求参数',
  `ip` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '请求IP',
  `cost_time` int NULL DEFAULT NULL COMMENT '耗时(毫秒)',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_create_time`(`create_time` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '操作日志表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of cms_log
-- ----------------------------
INSERT INTO `cms_log` VALUES (1, 1, 'admin', '用户管理', '删除用户', 'DELETE /user/3', '[3]', '0:0:0:0:0:0:0:1', 2, '2026-04-04 16:00:36');
INSERT INTO `cms_log` VALUES (2, 1, 'admin', '用户管理', '新增用户', 'POST /user/add', '[{\"avatar\":\"https://bekish.oss-cn-hangzhou.aliyuncs.com/avatar/2026/04/04/3d768dd2-898e-4183-97c7-09e1b78ae0ee.webp\",\"birthday\":\"2026-04-21\",\"createTime\":\"2026-04-04T17:21:07.346708500\",\"email\":\"2256398845@qq.com\",\"id\":4,\"nickname\":\"test3\",\"password\":\"$2a$10$1jATHSXM0VWBIpWEnX11re7KajKP.Ftv5dERhBJgp0iypL0bBZ4Ty\",\"phone\":\"15623500153\",\"remark\":\"test3\",\"role\":\"editor\",\"status\":1,\"updateTime\":\"2026-04-04T17:21:07.346708500\",\"username\":\"test3\"}]', '0:0:0:0:0:0:0:1', 164, '2026-04-04 17:21:07');

-- ----------------------------
-- Table structure for cms_menu
-- ----------------------------
DROP TABLE IF EXISTS `cms_menu`;
CREATE TABLE `cms_menu`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `parent_id` bigint NULL DEFAULT 0 COMMENT '父级ID',
  `name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '菜单名称',
  `path` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '路由路径',
  `component` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '组件路径',
  `icon` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '图标',
  `permission` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '权限标识',
  `type` tinyint NOT NULL COMMENT '类型：0目录 1菜单 2按钮',
  `sort` int NULL DEFAULT 0 COMMENT '排序',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 28 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '菜单权限表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of cms_menu
-- ----------------------------
INSERT INTO `cms_menu` VALUES (1, 0, '数据统计与可视化', NULL, NULL, 'TrendCharts', NULL, 0, 1, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (2, 1, '仪表盘', '/dashboard', 'dashboard/index', 'Monitor', NULL, 1, 1, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (3, 1, '访问统计', '/statistics', 'statistics/index', 'TrendCharts', NULL, 1, 2, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (4, 1, '内容分析', '/contents', 'contents/index', 'Histogram', NULL, 1, 3, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (5, 0, '系统管理', NULL, NULL, 'Setting', NULL, 0, 2, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (6, 5, '用户管理', '/users', 'user/index', 'Avatar', 'user:list', 1, 1, 1, '2026-03-29 14:09:10', '2026-04-10 12:50:19', 0);
INSERT INTO `cms_menu` VALUES (7, 5, '菜单管理', '/menus', 'menu/index', 'Menu', 'menu:list', 1, 2, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (8, 5, '操作日志', '/logs', 'log/index', 'Tickets', 'log:list', 1, 3, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (9, 0, '内容管理', NULL, NULL, 'Folder', NULL, 0, 3, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (10, 9, '文章管理', '/articles', 'article/index', 'Document', 'article:list', 1, 1, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (11, 9, '文章分类管理', '/categories', 'category/index', 'Folder', 'category:list', 1, 2, 1, '2026-03-29 14:09:10', '2026-04-10 12:50:47', 0);
INSERT INTO `cms_menu` VALUES (12, 9, '页面管理', '/pages', 'page/index', 'Edit', 'page:list', 1, 3, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (13, 9, '附件管理', '/attachments', 'attachment/index', 'Picture', 'attachment:list', 1, 4, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (14, 0, '个人中心与通知', NULL, NULL, 'User', NULL, 0, 4, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (15, 14, '个人中心', '/profile', 'profile/index', 'User', 'user:profile', 1, 1, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (16, 14, '通知中心', '/notifications', 'notification/index', 'Bell', 'notification:list', 1, 2, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (17, 14, '修改密码', '/password', 'password/index', 'Lock', 'user:password', 1, 3, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (18, 6, '新增用户', NULL, NULL, NULL, 'user:add', 2, 1, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (19, 6, '编辑用户', NULL, NULL, NULL, 'user:edit', 2, 2, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (20, 6, '删除用户', NULL, NULL, NULL, 'user:delete', 2, 3, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (21, 10, '新增文章', NULL, NULL, NULL, 'article:add', 2, 1, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (22, 10, '编辑文章', NULL, NULL, NULL, 'article:edit', 2, 2, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (23, 10, '删除文章', NULL, NULL, NULL, 'article:delete', 2, 3, 1, '2026-03-29 14:09:10', '2026-03-29 14:09:10', 0);
INSERT INTO `cms_menu` VALUES (24, 14, 'test', '', '', 'Menu', 'test', 2, 2, 1, '2026-03-29 14:09:10', '2026-04-01 17:42:46', 1);
INSERT INTO `cms_menu` VALUES (25, 5, '公告管理', '/announcement', 'announcement/index', 'Notification', 'announcement:list', 1, 1, 1, '2026-04-19 14:50:46', '2026-04-19 15:05:21', 0);
INSERT INTO `cms_menu` VALUES (26, 9, '我的文章', '/my-article', 'my-article/index', 'User', 'my-article:list', 1, 2, 1, '2026-04-23 19:06:03', '2026-04-23 19:08:13', 0);
INSERT INTO `cms_menu` VALUES (27, 9, '评论管理', '/comments', 'comment/index', 'ChatDotSquare', 'comment:list', 1, 5, 1, '2026-05-20 00:00:00', '2026-05-20 00:00:00', 0);

-- ----------------------------
-- Table structure for cms_notification
-- ----------------------------
DROP TABLE IF EXISTS `cms_notification`;
CREATE TABLE `cms_notification`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL COMMENT '接收用户ID',
  `article_id` bigint NULL DEFAULT NULL COMMENT '关联文章ID（评论/点赞通知时使用）',
  `type` tinyint NULL DEFAULT NULL COMMENT '类型：1系统消息 2评论回复 3文章点赞',
  `title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '标题',
  `content` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '内容',
  `is_read` tinyint NOT NULL DEFAULT 0 COMMENT '是否已读：0未读 1已读',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `like_count` int NULL DEFAULT 0 COMMENT '点赞数',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_notif_dedup`(`user_id` ASC, `article_id` ASC, `type` ASC, `is_read` ASC) USING BTREE COMMENT '点赞通知去重查询专用',
  CONSTRAINT `fk_notification_user` FOREIGN KEY (`user_id`) REFERENCES `cms_user` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 6 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '通知表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of cms_notification
-- ----------------------------
INSERT INTO `cms_notification` VALUES (1, 1, 1, NULL, 'test', '<p>test</p>', 1, '2026-04-20 13:32:21', 0);
INSERT INTO `cms_notification` VALUES (2, 2, 1, NULL, 'test', '<p>test</p>', 1, '2026-04-20 13:32:21', 0);
INSERT INTO `cms_notification` VALUES (4, 2, 3, 5, '收到点赞', '管理员 赞了你的文章《test》', 1, '2026-05-20 13:46:19', 1);
INSERT INTO `cms_notification` VALUES (5, 2, 2, 5, '收到评论回复', '管理员 在文章《test》中回复了你：111111111', 0, '2026-05-20 17:21:46', 0);

-- ----------------------------
-- Table structure for cms_page
-- ----------------------------
DROP TABLE IF EXISTS `cms_page`;
CREATE TABLE `cms_page`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `title` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '页面标题',
  `alias` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '别名',
  `content` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '页面内容',
  `template` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模板标识',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_alias`(`alias` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '页面表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of cms_page
-- ----------------------------
INSERT INTO `cms_page` VALUES (1, '关于我们', 'about', '<p>这是关于我们的页面内容。</p>', 'default', 1, '2026-03-29 14:10:31', '2026-04-13 22:00:18', 0);
INSERT INTO `cms_page` VALUES (2, '联系方式', 'contact', '<p>地址：xxx 电话：xxx</p>', 'default', 1, '2026-03-29 14:10:31', '2026-04-13 22:00:22', 0);

-- ----------------------------
-- Table structure for cms_role
-- ----------------------------
DROP TABLE IF EXISTS `cms_role`;
CREATE TABLE `cms_role`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '角色名称',
  `code` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '角色标识（admin/editor/user）',
  `description` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '描述',
  `status` tinyint NULL DEFAULT 1 COMMENT '状态：1启用 0禁用',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` tinyint NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_code`(`code` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of cms_role
-- ----------------------------
INSERT INTO `cms_role` VALUES (1, '管理员', 'admin', '拥有所有权限', 1, '2026-03-29 14:09:00', '2026-03-29 14:09:00', 0);
INSERT INTO `cms_role` VALUES (2, '内容审核员', 'editor', '内容审核权限（文章审核、评论审核）', 1, '2026-03-29 14:09:00', '2026-03-29 14:09:00', 0);
INSERT INTO `cms_role` VALUES (3, '普通用户', 'user', '读者/评论者，仅可登录用户端浏览、点赞、收藏、评论', 1, NOW(), NOW(), 0);

-- ----------------------------
-- Table structure for cms_role_menu
-- ----------------------------
DROP TABLE IF EXISTS `cms_role_menu`;
CREATE TABLE `cms_role_menu`  (
  `role_id` bigint NOT NULL COMMENT '角色ID',
  `menu_id` bigint NOT NULL COMMENT '菜单ID',
  PRIMARY KEY (`role_id`, `menu_id`) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色菜单关联表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of cms_role_menu
-- ----------------------------
INSERT INTO `cms_role_menu` VALUES (1, 1);
INSERT INTO `cms_role_menu` VALUES (1, 2);
INSERT INTO `cms_role_menu` VALUES (1, 3);
INSERT INTO `cms_role_menu` VALUES (1, 4);
INSERT INTO `cms_role_menu` VALUES (1, 5);
INSERT INTO `cms_role_menu` VALUES (1, 6);
INSERT INTO `cms_role_menu` VALUES (1, 7);
INSERT INTO `cms_role_menu` VALUES (1, 8);
INSERT INTO `cms_role_menu` VALUES (1, 9);
INSERT INTO `cms_role_menu` VALUES (1, 10);
INSERT INTO `cms_role_menu` VALUES (1, 11);
INSERT INTO `cms_role_menu` VALUES (1, 12);
INSERT INTO `cms_role_menu` VALUES (1, 13);
INSERT INTO `cms_role_menu` VALUES (1, 14);
INSERT INTO `cms_role_menu` VALUES (1, 15);
INSERT INTO `cms_role_menu` VALUES (1, 16);
INSERT INTO `cms_role_menu` VALUES (1, 17);
INSERT INTO `cms_role_menu` VALUES (1, 18);
INSERT INTO `cms_role_menu` VALUES (1, 19);
INSERT INTO `cms_role_menu` VALUES (1, 20);
INSERT INTO `cms_role_menu` VALUES (1, 21);
INSERT INTO `cms_role_menu` VALUES (1, 22);
INSERT INTO `cms_role_menu` VALUES (1, 23);
INSERT INTO `cms_role_menu` VALUES (1, 25);
INSERT INTO `cms_role_menu` VALUES (1, 26);
INSERT INTO `cms_role_menu` VALUES (1, 27);
INSERT INTO `cms_role_menu` VALUES (2, 1);
INSERT INTO `cms_role_menu` VALUES (2, 2);
INSERT INTO `cms_role_menu` VALUES (2, 3);
INSERT INTO `cms_role_menu` VALUES (2, 4);
INSERT INTO `cms_role_menu` VALUES (2, 9);
INSERT INTO `cms_role_menu` VALUES (2, 10);
INSERT INTO `cms_role_menu` VALUES (2, 12);
INSERT INTO `cms_role_menu` VALUES (2, 13);
INSERT INTO `cms_role_menu` VALUES (2, 14);
INSERT INTO `cms_role_menu` VALUES (2, 15);
INSERT INTO `cms_role_menu` VALUES (2, 16);
INSERT INTO `cms_role_menu` VALUES (2, 17);
INSERT INTO `cms_role_menu` VALUES (2, 26);
INSERT INTO `cms_role_menu` VALUES (2, 27);

-- ----------------------------
-- Table structure for cms_audit_log
-- ----------------------------
DROP TABLE IF EXISTS `cms_audit_log`;
CREATE TABLE `cms_audit_log`  (
  `event_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '事件ID（消费端幂等键：outbox eventId → AMQP messageId）',
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `target_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '审核目标类型：ARTICLE-文章，COMMENT-评论',
  `target_id` bigint NOT NULL COMMENT '审核目标ID（文章ID或评论ID）',
  `auditor_id` bigint NOT NULL COMMENT '审核员用户ID',
  `auditor_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '审核员用户名（冗余，便于查询）',
  `action` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '操作类型：OFFLINE-下架，DISABLE-禁用，ENABLE-启用，DELETE-删除',
  `reason` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '审核原因/备注',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_target`(`target_type` ASC, `target_id` ASC) USING BTREE,
  UNIQUE INDEX `uk_event_id`(`event_id` ASC) USING BTREE,
  INDEX `idx_auditor`(`auditor_id` ASC) USING BTREE,
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '审核记录表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cms_user
-- ----------------------------
DROP TABLE IF EXISTS `cms_user`;
CREATE TABLE `cms_user`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户名',
  `password` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '密码（加密后）',
  `nickname` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '昵称',
  `email` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '邮箱',
  `role` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'editor' COMMENT '角色：admin-管理员，editor-内容审核员，user-普通用户',
  `role_id` bigint NULL DEFAULT NULL COMMENT '角色ID',
  `dept_id` bigint NULL DEFAULT NULL COMMENT '部门ID',
  `phone` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '手机号',
  `last_login_time` datetime NULL DEFAULT NULL COMMENT '最后登录时间',
  `last_login_ip` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '最后登录IP',
  `gender` tinyint NULL DEFAULT 0 COMMENT '性别：0未知 1男 2女',
  `birthday` date NULL DEFAULT NULL COMMENT '生日',
  `remark` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '备注',
  `avatar` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '头像URL',
  `status` tinyint(1) NOT NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `deleted` tinyint(1) NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_username`(`username` ASC) USING BTREE,
  INDEX `idx_role`(`role` ASC) USING BTREE,
  INDEX `fk_user_role`(`role_id` ASC) USING BTREE,
  INDEX `fk_user_dept`(`dept_id` ASC) USING BTREE,
  CONSTRAINT `fk_user_dept` FOREIGN KEY (`dept_id`) REFERENCES `cms_dept` (`id`) ON DELETE SET NULL ON UPDATE RESTRICT,
  CONSTRAINT `fk_user_role` FOREIGN KEY (`role_id`) REFERENCES `cms_role` (`id`) ON DELETE SET NULL ON UPDATE RESTRICT
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Records of cms_user
-- ----------------------------
INSERT INTO `cms_user` VALUES (1, 'admin', '$2a$10$15sYeQr4QLmKry/mhurLvOqmxJIY5k0Cksn2e//IPLbMGlei7L9pu', '管理员', '2256398845@qq.com', 'admin', 1, 1, '15623500159', '2026-05-20 18:10:29', '0:0:0:0:0:0:0:1', 1, '2003-11-27', '管理大大', 'https://bekish.oss-cn-hangzhou.aliyuncs.com/3c69dba4-d2cd-471a-8e7a-a458b4bf476b.jpg', 1, '2026-03-25 13:47:19', '2026-03-29 16:26:30', 0);
INSERT INTO `cms_user` VALUES (2, 'test', '$2a$10$15sYeQr4QLmKry/mhurLvOqmxJIY5k0Cksn2e//IPLbMGlei7L9pu', 'test', 'test', 'editor', 2, 2, '15623500158', '2026-05-20 13:46:32', '0:0:0:0:0:0:0:1', 0, '2026-03-29', 'test', 'https://bekish.oss-cn-hangzhou.aliyuncs.com/avatar/2026/03/29/c5b73d0a-5d00-41e8-af86-f2241a35b4cf.webp', 1, '2026-03-29 16:27:24', '2026-03-29 18:32:05', 0);

-- ----------------------------
-- Table structure for cms_user_follow
-- ----------------------------
DROP TABLE IF EXISTS `cms_user_follow`;
CREATE TABLE `cms_user_follow`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `follower_id` bigint NOT NULL COMMENT '关注者ID（粉丝）',
  `followed_id` bigint NOT NULL COMMENT '被关注者ID（作者）',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '关注时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_follow`(`follower_id` ASC, `followed_id` ASC) USING BTREE,
  INDEX `idx_follower`(`follower_id` ASC) USING BTREE,
  INDEX `idx_followed`(`followed_id` ASC) USING BTREE,
  CONSTRAINT `fk_follow_follower` FOREIGN KEY (`follower_id`) REFERENCES `cms_user` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT,
  CONSTRAINT `fk_follow_followed` FOREIGN KEY (`followed_id`) REFERENCES `cms_user` (`id`) ON DELETE CASCADE ON UPDATE RESTRICT
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户关注表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cms_report
-- ----------------------------
DROP TABLE IF EXISTS `cms_report`;
CREATE TABLE `cms_report`  (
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
  INDEX `idx_target`(`target_type` ASC, `target_id` ASC) USING BTREE,
  INDEX `idx_reporter`(`reporter_id` ASC) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '内容举报表' ROW_FORMAT = Dynamic;

-- ==================== DDL 变更记录 ====================
-- 2026-05-24：cms_article 表新增 comment_count 冗余字段（评论数，避免列表查询时每行子查询 COUNT）

-- 1. 新增字段（如果表已存在，执行 ALTER TABLE）
-- ALTER TABLE `cms_article` ADD COLUMN `comment_count` int NULL DEFAULT 0 COMMENT '评论数（冗余字段，评论增删时同步更新）' AFTER `auditor_id`;

-- 2. 初始化已有文章的评论数（根据 cms_comment 表中 status=1 且 deleted=0 的记录统计）
-- UPDATE `cms_article` a SET a.comment_count = (SELECT COUNT(*) FROM `cms_comment` cmt WHERE cmt.article_id = a.id AND cmt.status = 1 AND cmt.deleted = 0);

-- 2026-05-24：cms_role 表新增 user 角色（普通用户，用于用户端登录）
-- INSERT INTO `cms_role` VALUES (3, '普通用户', 'user', '读者/评论者，仅可登录用户端浏览、点赞、收藏、评论', 1, NOW(), NOW(), 0);

-- 2026-05-24：cms_user 表 email 字段新增唯一索引（一个邮箱只能注册一个账号）
-- ALTER TABLE `cms_user` ADD UNIQUE INDEX `uk_email` (`email`) COMMENT '邮箱唯一索引，确保一个邮箱只能注册一个账号';

-- 2026-06-07：cms_notification 表新增复合索引（点赞通知去重查询和删除专用）
-- ALTER TABLE `cms_notification` ADD INDEX `idx_notif_dedup` (`user_id`, `article_id`, `type`, `is_read`) COMMENT '点赞通知去重查询专用';

-- 2026-06-08：cms_user 表新增 email_notify 字段（邮件通知开关）
-- ALTER TABLE `cms_user` ADD COLUMN `email_notify` INT DEFAULT 1 COMMENT '邮件通知开关：1=开启 0=关闭' AFTER `email`;

-- 2026-06-08：新增 cms_read_history 表（用户阅读历史）

-- 2026-06-08：新增 cms_report 表（内容举报）—— 见上方 CREATE TABLE 语句，已建表则无需重复执行

-- 2026-06-08：cms_menu 新增举报管理菜单（admin 角色可见）
-- INSERT INTO `cms_menu` (`parent_id`, `name`, `path`, `component`, `icon`, `type`, `permission`, `sort`, `status`, `create_time`, `update_time`, `deleted`)
-- VALUES (0, '举报管理', '/reports', 'report/index', 'Warning', 1, 'report:page', 15, 1, NOW(), NOW(), 0);

-- 2026-06-07：新增 cms_comment_like 表（评论点赞记录，含唯一索引防重复）
-- 见上方 CREATE TABLE 语句，若已建表则执行：
-- ALTER TABLE `cms_comment_like` ADD UNIQUE INDEX `uk_comment_user` (`comment_id`, `user_id`) COMMENT '防重复点赞+加速toggle查询';

-- ----------------------------
-- Table structure for cms_series
-- ----------------------------
DROP TABLE IF EXISTS `cms_series`;
CREATE TABLE `cms_series`  (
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
  INDEX `idx_author`(`author_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文章系列/专栏表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cms_series_article
-- ----------------------------
DROP TABLE IF EXISTS `cms_series_article`;
CREATE TABLE `cms_series_article`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `series_id` bigint NOT NULL COMMENT '系列ID',
  `article_id` bigint NOT NULL COMMENT '文章ID',
  `sort` int NULL DEFAULT 0 COMMENT '在系列中的排序（数值越小越靠前）',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '添加时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE KEY `uk_series_article`(`series_id` ASC, `article_id` ASC) USING BTREE COMMENT '防重复添加',
  INDEX `idx_series_id`(`series_id` ASC) USING BTREE,
  INDEX `idx_article_id`(`article_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '系列-文章关联表' ROW_FORMAT = Dynamic;

-- 2026-06-09：新增 cms_series + cms_series_article 表（文章系列/专栏功能）

-- 2026-06-09：cms_menu 新增系列管理菜单（归属内容管理，admin 角色可见）
-- INSERT INTO `cms_menu` (`parent_id`, `name`, `path`, `component`, `icon`, `type`, `permission`, `sort`, `status`, `create_time`, `update_time`, `deleted`)
-- VALUES (9, '系列管理', '/series', 'series/index', 'FolderOpened', 1, 'series:page', 7, 1, NOW(), NOW(), 0);

-- 2026-06-09：cms_article 新增 content_markdown 字段（Markdown 编辑模式下保存的原始文本）
-- ALTER TABLE `cms_article` ADD COLUMN `content_markdown` TEXT NULL COMMENT 'Markdown原文（Markdown编辑模式下保存的原始文本，富文本模式下为NULL）' AFTER `content`;

-- 2026-06-09：cms_article 新增 summary_ai 字段（AI 摘要标记）
-- ALTER TABLE `cms_article` ADD COLUMN `summary_ai` TINYINT DEFAULT 0 COMMENT '是否AI生成摘要：0=否 1=是' AFTER `summary`;

-- 2026-06-09：cms_article + cms_comment 新增 ai_risk 字段（AI 内容审核风险等级）
-- ALTER TABLE `cms_article` ADD COLUMN `ai_risk` VARCHAR(20) NULL COMMENT 'AI审核风险等级：LOW/MEDIUM/HIGH' AFTER `content_markdown`;
-- ALTER TABLE `cms_comment` ADD COLUMN `ai_risk` VARCHAR(20) NULL COMMENT 'AI审核风险等级：LOW/MEDIUM/HIGH' AFTER `content`;

-- ----------------------------
-- Table structure for cms_tag
-- ----------------------------
DROP TABLE IF EXISTS `cms_tag`;
CREATE TABLE `cms_tag`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `name` varchar(50) NOT NULL COMMENT '标签名称',
  `article_count` int NULL DEFAULT 0 COMMENT '关联文章数（冗余字段，文章标签增删时同步更新）',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_tag_name`(`name` ASC) USING BTREE COMMENT '标签名唯一'
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '标签表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cms_article_tag
-- ----------------------------
DROP TABLE IF EXISTS `cms_article_tag`;
CREATE TABLE `cms_article_tag`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `article_id` bigint NOT NULL COMMENT '文章ID',
  `tag_id` bigint NOT NULL COMMENT '标签ID',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_article_tag`(`article_id` ASC, `tag_id` ASC) USING BTREE COMMENT '防重复关联',
  INDEX `idx_article_id`(`article_id` ASC) USING BTREE,
  INDEX `idx_tag_id`(`tag_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文章-标签关联表' ROW_FORMAT = Dynamic;

-- 2026-06-10：新增 cms_tag + cms_article_tag 表（文章标签系统，Write 页面标签选择器落库）

-- 2026-06-11：cms_article 新增 scheduled_publish_time 字段（定时发布）
-- ALTER TABLE `cms_article` ADD COLUMN `scheduled_publish_time` datetime NULL DEFAULT NULL COMMENT '定时发布时间：NULL=立即发布，非NULL=到时间后由定时任务自动发布' AFTER `status`;
-- 定时任务 ScheduledPublishTask 每 30s 扫描 status=0 AND scheduled_publish_time <= NOW() 的文章并发布

-- 2026-06-11：新增 cms_article_version 表（文章版本历史，每次保存/发布自动快照）

-- ----------------------------
-- Table structure for cms_read_history
-- ----------------------------
DROP TABLE IF EXISTS `cms_read_history`;
CREATE TABLE `cms_read_history`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `article_id` bigint NOT NULL COMMENT '文章ID',
  `article_title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '文章标题快照（读时快照，避免跨域 JOIN）',
  `article_cover` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '文章封面快照（读时快照，可为空）',
  `read_time` datetime NOT NULL COMMENT '阅读时间',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_article_time`(`user_id` ASC, `article_id` ASC, `read_time` ASC) USING BTREE COMMENT '同一用户同一文章同一时间不重复记录',
  INDEX `idx_user_id`(`user_id` ASC) USING BTREE,
  INDEX `idx_article_id`(`article_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户阅读历史表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cms_article_version
-- ----------------------------
DROP TABLE IF EXISTS `cms_article_version`;
CREATE TABLE `cms_article_version`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `article_id` bigint NOT NULL COMMENT '关联的文章ID',
  `title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '版本时的标题',
  `content` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '版本时的正文（HTML）',
  `content_markdown` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '版本时的Markdown原文',
  `version` int NOT NULL COMMENT '版本号（从1递增）',
  `change_note` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '变更备注（如：手动保存、发布、自动保存等）',
  `create_time` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_article_id`(`article_id` ASC) USING BTREE,
  INDEX `idx_article_version`(`article_id` ASC, `version` ASC) USING BTREE COMMENT '按文章+版本号查询'
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文章版本历史表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for outbox（事务性发件箱，阶段 4.2 Step 2b-0）
-- ----------------------------
DROP TABLE IF EXISTS `outbox`;
CREATE TABLE `outbox`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '自增主键（relay 按 id 顺序处理）',
  `event_id` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '事件唯一 ID（消费端幂等键）',
  `event_type` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '事件类型，如 COMMENT_COUNT_CHANGED',
  `exchange_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'RabbitMQ exchange',
  `routing_key` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT 'RabbitMQ 路由键',
  `payload` json NOT NULL COMMENT '事件体（JSON 字符串）',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '0=待投递 1=已投递 2=投递失败（超过重试上限）',
  `retry_count` int NOT NULL DEFAULT 0 COMMENT '已重试次数',
  `next_retry_at` datetime NULL DEFAULT NULL COMMENT '下次可重试时间（NULL=立即）',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `published_at` datetime NULL DEFAULT NULL COMMENT '投递成功时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_event_id`(`event_id` ASC) USING BTREE,
  INDEX `idx_status_next_retry`(`status` ASC, `next_retry_at` ASC) USING BTREE,
  INDEX `idx_created_at`(`created_at` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '事务性发件箱：业务事务内记录事件，relay 投递 MQ（发布方服务专用）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for cms_article_snapshot（A2，交互域读模型）
-- ----------------------------
DROP TABLE IF EXISTS `cms_article_snapshot`;
CREATE TABLE `cms_article_snapshot`  (
  `article_id` bigint NOT NULL COMMENT '文章ID（与内容域 cms_article.id 对应）',
  `title` varchar(200) NOT NULL DEFAULT '' COMMENT '标题快照',
  `author_id` bigint NULL DEFAULT NULL COMMENT '作者ID快照',
  `status` tinyint NOT NULL DEFAULT 0 COMMENT '状态快照：0草稿 1已发布 2已下架',
  `event_at` bigint NOT NULL DEFAULT 0 COMMENT '最近一次事件时间戳（毫秒）',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '投影更新时间',
  PRIMARY KEY (`article_id`) USING BTREE,
  INDEX `idx_author`(`author_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文章快照读模型（CQRS；由 ARTICLE_SNAPSHOT_CHANGED 维护）' ROW_FORMAT = Dynamic;
SET FOREIGN_KEY_CHECKS = 1;
