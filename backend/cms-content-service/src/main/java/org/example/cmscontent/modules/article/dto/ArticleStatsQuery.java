package org.example.cmscontent.modules.article.dto;

import lombok.Data;

/**
 * 文章统计查询条件（跨模块专用）
 *
 * <h3>为什么用 DTO 表达条件，而不是让调用方传 Mapper/Wrapper</h3>
 * <p>
 * 改造前 {@code CmsTools} 是这样查的：
 * </p>
 * <pre>
 * articleService.list(new LambdaQueryWrapper&lt;Article&gt;()
 *         .eq(Article::getStatus, 1)
 *         .orderByDesc(Article::getViews)
 *         .last("LIMIT 5"));
 * </pre>
 * <p>
 * 这行代码把「表结构（哪个字段）」「SQL 片段（LIMIT）」「实体类型」三样东西
 * 都泄漏给了 AI 模块。拆服务后 {@code LambdaQueryWrapper} 根本传不过网络。
 * </p>
 * <p>
 * 改成用一个只有业务语义的条件对象：想要什么排序、要不要筛关键词、取多少条。
 * 具体怎么翻译成 SQL，是文章模块自己的事。
 * </p>
 */
@Data
public class ArticleStatsQuery {

    /** 按发布时间倒序 */
    public static final String ORDER_BY_PUBLISH_TIME = "publishTime";

    /** 按阅读量倒序 */
    public static final String ORDER_BY_VIEWS = "views";

    /** 默认返回条数上限（防止调用方一次拉全表） */
    public static final int DEFAULT_LIMIT = 100;

    /** 最大允许条数 */
    public static final int MAX_LIMIT = 500;

    /**
     * 作者ID：null 表示全站（不限作者）
     * <p>AI 助手的"我的文章统计"传当前用户ID，"全站统计"传 null。</p>
     */
    private Long authorId;

    /** 状态筛选：1=已发布 0=草稿；null 表示不筛 */
    private Integer status;

    /** 关键词：同时匹配标题和正文；null 或空表示不筛 */
    private String keyword;

    /**
     * 排序方式，取值见 {@link #ORDER_BY_PUBLISH_TIME} / {@link #ORDER_BY_VIEWS}；
     * null 表示不指定排序（由数据库默认顺序返回）
     */
    private String orderBy;

    /** 返回条数（会被夹在 1..{@link #MAX_LIMIT} 之间） */
    private int limit = DEFAULT_LIMIT;

    /**
     * 取生效的条数：非法值回落到默认值，超过上限则截断
     *
     * @return 落在 [1, MAX_LIMIT] 之间的条数
     */
    public int effectiveLimit() {
        if (limit <= 0) {
            return DEFAULT_LIMIT;
        }
        return Math.min(limit, MAX_LIMIT);
    }
}
