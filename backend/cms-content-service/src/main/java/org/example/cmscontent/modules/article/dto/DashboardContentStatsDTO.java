package org.example.cmscontent.modules.article.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 仪表盘用的内容域聚合统计（Step 2b-4）
 *
 * <h3>为什么是"粗粒度"接口</h3>
 * <p>
 * 仪表盘需要"文章总数 + 7 天发布趋势 + 我的文章ID（用于拼 PV）"。
 * 如果拆成 3 个细粒度方法，Step 3 拆服务后仪表盘一页要发 3 次 Feign；
 * 这里一次返回，BFF 只发 1 次。
 * </p>
 */
@Data
public class DashboardContentStatsDTO {

    /** 文章总数（deleted=0，含草稿；authorId 非空时为该作者的文章数） */
    private long totalArticles;

    /** 近 7 天每天新建文章数（[{date: java.sql.Date, count: n}]，可直接给趋势图用） */
    private List<Map<String, Object>> articleTrend;

    /** 该作者的文章ID列表（authorId 为空时为空列表）；供 BFF 去访问日志拼"我的文章 PV" */
    private List<Long> articleIds;
}
