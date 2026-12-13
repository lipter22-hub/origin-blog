package org.example.cmscontent.modules.article.dto;

import lombok.Data;

/**
 * 文章统计结果（供 AI 助手等跨模块场景使用）
 *
 * <p>
 * 只含 3 个计数。{@code unpublished}（未发布）由调用方算：
 * 它的定义是 {@code total - published}，属于展示口径，不必固化在这里。
 * </p>
 */
@Data
public class ArticleStatsDTO {

    /** 文章总数（不含逻辑删除） */
    private long total;

    /** 已发布数（status=1） */
    private long published;

    /** 草稿数（status=0） */
    private long draft;
}
