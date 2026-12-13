package org.example.cmscontent.modules.article.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文章版本视图（对外接口返回）
 *
 * <h3>为什么不再直接返回 {@code ArticleVersion} 实体</h3>
 * <p>
 * 改造前 {@code PublicArticleVersionController} 的两个接口都返回实体：
 * {@code Result<List<ArticleVersion>>} 和 {@code Result<ArticleVersion>}。
 * 拆服务后实体类型过不了进程边界，而且响应字段由表结构决定。
 * </p>
 *
 * <h3>字段按前端实际用途定（已核对 cms-web/src/components/VersionHistory.vue）</h3>
 * <ul>
 *   <li>{@code id} —— 列表 key / 选中态</li>
 *   <li>{@code version} —— 显示 "v{{ }}"，回滚确认文案里也用</li>
 *   <li>{@code changeNote} —— 列表右侧说明、预览标题</li>
 *   <li>{@code title} —— 列表里的标题</li>
 *   <li>{@code createTime} —— formatTime(...) 显示</li>
 *   <li>{@code content} / {@code contentMarkdown} —— 预览区 v-html</li>
 *   <li>{@code articleId} —— 控制器内部做"是否作者"校验用</li>
 * </ul>
 */
@Data
public class ArticleVersionVO {

    /** 版本ID */
    private Long id;

    /** 所属文章ID */
    private Long articleId;

    /** 标题（该版本保存时的标题） */
    private String title;

    /** 正文 HTML */
    private String content;

    /** Markdown 原文（可能为 null） */
    private String contentMarkdown;

    /** 版本号（1、2、3…） */
    private Integer version;

    /** 变更说明（如"发布"、"回滚前快照"） */
    private String changeNote;

    /** 创建时间 */
    private LocalDateTime createTime;
}
