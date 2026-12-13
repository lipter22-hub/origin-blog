package org.example.cmscontent.modules.article.dto;

import lombok.Data;

/**
 * 文章内容快照（供跨模块的"读内容/写内容"场景使用）
 *
 * <h3>谁在用</h3>
 * <table border="1">
 *   <caption>使用场景</caption>
 *   <tr><th>场景</th><th>用到字段</th></tr>
 *   <tr><td>AI 审核文章正文</td><td>id / content</td></tr>
 *   <tr><td>全量重建 RAG 索引</td><td>id / content</td></tr>
 *   <tr><td>版本回滚前保存快照</td><td>id / title / content / contentMarkdown</td></tr>
 * </table>
 *
 * <p>
 * 为什么用一个 DTO 覆盖三种场景：它们的字段集合是包含关系，且都表示
 * "文章的可编辑内容"。如果拆成 3 个几乎同构的类，维护成本大于收益。
 * </p>
 * <p>
 * ⚠️ 不含 {@code summary}、审计字段、统计字段 —— 那些不属于"内容"。
 * </p>
 */
@Data
public class ArticleContentDTO {

    /** 文章ID */
    private Long id;

    /** 标题（版本回滚需要） */
    private String title;

    /** 正文（HTML） */
    private String content;

    /** Markdown 原文（版本回滚需要；可能为 null） */
    private String contentMarkdown;
}
