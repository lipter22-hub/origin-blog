package org.example.cmscontent.modules.article.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文章「统计行」（供跨模块做聚合统计使用）
 *
 * <h3>为什么是"统计行"而不是 ArticleBriefDTO</h3>
 * <p>
 * AI 助手（{@code CmsTools}）需要做各种统计：分类分布、标签使用次数、评论数排行、
 * 最近发布、热门文章。这些场景共同需要的是"一批文章的若干计量字段"，
 * 但每个场景用到的子集又不同：
 * </p>
 * <table border="1">
 *   <caption>各统计场景用到的字段</caption>
 *   <tr><th>场景</th><th>字段</th></tr>
 *   <tr><td>分类分布</td><td>categoryId</td></tr>
 *   <tr><td>标签统计</td><td>id</td></tr>
 *   <tr><td>评论数排行</td><td>id / title / commentCount</td></tr>
 *   <tr><td>最近发布</td><td>id / title / publishTime</td></tr>
 *   <tr><td>热门文章</td><td>id / title / views / likes</td></tr>
 * </table>
 * <p>
 * 如果为每个场景单独造一个窄 DTO，会产生 5 个几乎同构的类；
 * 所以这里用一个"统计行"DTO 承载这些计量字段 —— 但**严格限制在统计所需**，
 * 不含 {@code content}（正文）、{@code summaryAi}、审计字段等。
 * </p>
 *
 * <p>
 * ⚠️ 不要往这里加展示类字段（封面、作者名等）。展示场景用
 * {@link org.example.cmscontent.modules.article.vo.PublicArticleVO}。
 * </p>
 */
@Data
public class ArticleStatRowDTO {

    /** 文章ID */
    private Long id;

    /** 标题 */
    private String title;

    /** 状态：1=已发布 0=草稿 */
    private Integer status;

    /** 分类ID（可能为 null，表示未分类） */
    private Long categoryId;

    /** 评论数（冗余字段，可能为 null） */
    private Integer commentCount;

    /** 阅读量（可能为 null） */
    private Integer views;

    /** 点赞数（可能为 null） */
    private Integer likes;

    /** 发布时间（DDL 允许 NULL） */
    private LocalDateTime publishTime;
}
