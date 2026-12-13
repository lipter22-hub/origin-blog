package org.example.cmscontent.modules.article.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 统计页"编辑视角"用的文章聚合统计（Step 2b-4）
 *
 * <h3>为什么有它</h3>
 * <p>
 * 统计页的编辑视角历史上直接查 {@code cms_article}（连 {@code cms_user} 取昵称）。
 * Step 3 文章表搬到 content-service 后这些 SQL 会断，改成内容域提供聚合读接口，
 * 统计页（交互/报表）只调一次即可，不需要跨服务多次查询。
 * </p>
 *
 * <h3>口径说明</h3>
 * <p>
 * 保持与原 SQL 完全一致：文章数含草稿/下架（deleted=0）、本月数按 create_time、
 * 总阅读量为 views 求和、Top10 按 views 降序。
 * </p>
 */
@Data
public class EditorArticleStatsDTO {

    /** 该作者文章总数（deleted=0，含草稿/下架） */
    private long articleCount;

    /** 本月新建文章数 */
    private long monthlyCount;

    /** 该作者文章总阅读量 */
    private long totalViews;

    /** 近 7 天每天新建文章数（[{date: java.sql.Date, count: n}]） */
    private List<Map<String, Object>> trend;

    /** 分类分布：[{name: 分类名, value: 篇数}] */
    private List<Map<String, Object>> categoryDistribution;

    /** 阅读量 Top10：[{id, title, views, categoryName, authorName}]，authorName 取文章快照列 */
    private List<Map<String, Object>> topArticles;
}
