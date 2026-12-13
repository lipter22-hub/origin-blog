-- 测试数据
INSERT INTO cms_user (id, username, password, nickname, role) VALUES
(1, 'admin', 'pass', '管理员', 'admin'),
(2, 'test', 'pass', '测试用户', 'user');

INSERT INTO cms_category (id, name) VALUES
(1, 'Java'), (2, '前端');

INSERT INTO cms_article (id, title, summary, content, category_id, author_id, author_name, status) VALUES
(1, 'Spring Boot 入门', 'Spring Boot 基础教程', '<p>Hello Spring</p>', 1, 2, '测试用户', 1),
(2, 'Vue3 实战', 'Vue3 项目实战', '<p>Hello Vue</p>', 2, 2, '测试用户', 1),
(3, '草稿文章', '未发布', '<p>draft</p>', null, 2, '测试用户', 0);

INSERT INTO cms_tag (id, name, article_count) VALUES
(1, 'Java', 0), (2, 'Spring', 0), (3, 'Vue', 0), (4, '前端', 0);

INSERT INTO cms_article_tag (article_id, tag_id) VALUES
(1, 1), (1, 2);

INSERT INTO cms_series (id, author_id, title, description, article_count) VALUES
(1, 2, 'Spring 实战系列', '从零到一学 Spring', 2);

INSERT INTO cms_series_article (series_id, article_id, sort) VALUES
(1, 1, 0), (1, 2, 1);

-- 更新标签计数
UPDATE cms_tag SET article_count = (SELECT COUNT(*) FROM cms_article_tag WHERE tag_id = 1) WHERE id = 1;
UPDATE cms_tag SET article_count = (SELECT COUNT(*) FROM cms_article_tag WHERE tag_id = 2) WHERE id = 2;
