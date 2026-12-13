package org.example.cmscontent.modules.article.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 草稿保存/更新入参
 *
 * <h3>为什么不再让 Controller 传 {@code Article} 实体</h3>
 * <p>
 * 改造前 {@code PublicUserController} 的创建/更新草稿接口都是
 * {@code @RequestBody Article article} —— 客户端能塞进
 * {@code status / deleted / authorId / authorName / views / likeCount / aiRisk}
 * 这些不该由它决定的字段（当前靠控制器里几行覆盖挡住）。
 * </p>
 *
 * <h3>字段按前端实际 payload 定（已核对 cms-web/src/views/Write/index.vue:397 buildPayload）</h3>
 * <pre>
 * { title, cover, categoryId, summary, tagIds, content, contentMarkdown,
 *   seriesId, scheduledPublishTime }
 * </pre>
 * <p>
 * 其中 {@code seriesId} 后端一直没消费（系列归属由 {@code addArticleToSeries} 单独接口处理），
 * 所以这里不收录，行为不变。
 * </p>
 */
@Data
public class ArticleDraftParam {

    /** 标题 */
    private String title;

    /** 正文 HTML（Markdown 模式下是渲染后的 HTML） */
    private String content;

    /** Markdown 原文（富文本模式下为 null） */
    private String contentMarkdown;

    /** 封面图 URL */
    private String cover;

    /** 分类ID */
    private Long categoryId;

    /** 摘要 */
    private String summary;

    /** 标签ID列表（null 表示"不修改已有标签"） */
    private List<Long> tagIds;

    /** 定时发布时间（可为 null；允许显式设 null 表示"取消定时"） */
    private LocalDateTime scheduledPublishTime;
}
