package org.example.cmscontent.modules.article.dto;

import lombok.Data;

/**
 * 文章摘要上下文（供 AI 摘要模块读取）
 *
 * <h3>为什么需要这个 DTO</h3>
 * <p>
 * 改造前 {@code AiSummaryServiceImpl} 用 {@code articleService.getById(articleId)}
 * 拿整个 {@code Article} 实体，只用其中 3 个字段：{@code content / summary / summaryAi}。
 * 拿整实体意味着 AI 模块能读到 {@code authorId / aiRisk / deleted / auditorId} 等
 * 与摘要无关的字段 —— 而这些字段的语义它并不需要知道。
 * </p>
 *
 * <h3>三个字段各自的用途</h3>
 * <ul>
 *   <li>{@code content} —— 提取纯文本，喂给模型</li>
 *   <li>{@code summary} —— 已有摘要时跳过（不覆盖用户手写的）</li>
 *   <li>{@code summaryAi} —— 1 表示这条摘要是 AI 生成的，可以覆盖；0/null 表示用户手写</li>
 * </ul>
 */
@Data
public class ArticleSummaryContextDTO {

    /** 文章ID */
    private Long id;

    /** 正文（HTML） */
    private String content;

    /** 当前摘要（可能为 null） */
    private String summary;

    /** 摘要来源：1=AI 生成，0/null=用户手写 */
    private Integer summaryAi;
}
