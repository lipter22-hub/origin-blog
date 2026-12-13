package org.example.cmscontent.modules.article.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * sitemap 条目（只含爬虫需要的字段）
 *
 * <p>
 * sitemap.xml 每个 URL 只需要「文章ID（拼链接）」和「最后修改时间（lastmod）」。
 * 改造前 SEO 控制器用 {@code articleMapper.selectList(...)} 拉出整行 Article ——
 * 包括正文 HTML、审计字段 —— 只为了取这两个值。
 * </p>
 */
@Data
public class ArticleSitemapDTO {

    /** 文章ID */
    private Long id;

    /** 发布时间（DDL 允许 NULL） */
    private LocalDateTime publishTime;
}
