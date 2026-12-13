package org.example.cmscontent.modules.article.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文章卡片（供"相关推荐"这类轻量展示场景）
 *
 * <h3>为什么需要它：原来这里是直接把实体丢给前端的</h3>
 * <p>
 * 改造前 {@code PublicAiRecommendController} 的写法是：
 * </p>
 * <pre>
 * List&lt;Article&gt; articles = articleMapper.selectBatchIds(similarIds);
 * articles.forEach(a -&gt; a.setContent(null));   // 手动把正文置空
 * return Result.success(articles);
 * </pre>
 * <p>
 * 问题：<b>整个 cms_article 实体被序列化成了公开 API 的响应</b>，
 * 包括 {@code auditorId}、{@code deleted}、{@code aiRisk} 这些内部字段；
 * 而且"不要正文"靠手动 setContent(null) 保证，新增字段时很容易忘。
 * </p>
 * <p>
 * 前端实际只用了 {@code id / title / summary / cover} 四个字段
 * （见 cms-web/src/views/Article/detail.vue 的 ai-rec-card 部分），
 * 所以用这个 DTO 收口：不多给、不漏给。
 * </p>
 */
@Data
public class ArticleCardDTO {

    /** 文章ID */
    private Long id;

    /** 标题 */
    private String title;

    /** 摘要 */
    private String summary;

    /** 封面图URL */
    private String cover;

    /** 发布时间（可能为 null） */
    private LocalDateTime publishTime;
}
