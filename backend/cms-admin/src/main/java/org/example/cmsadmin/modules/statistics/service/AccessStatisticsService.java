package org.example.cmsadmin.modules.statistics.service;

import org.example.cmsadmin.modules.statistics.vo.AccessStatsVO;

import java.util.List;
import java.util.Map;

/**
 * 访问统计服务（统计域：只读 {@code cms_access_log}）
 *
 * <h3>职责边界（Step 2b-4 之后）</h3>
 * <p>
 * 本服务只负责"流量数据"；编辑视角需要的文章数/阅读量等属于内容域，
 * 一律通过 {@code ArticleService.getEditorArticleStats(...)} 获取，不再直接查 {@code cms_article}。
 * </p>
 */
public interface AccessStatisticsService {

    /**
     * 访问统计页数据（管理员=全站流量；编辑=自己的文章统计）
     *
     * @return 统计 VO
     */
    AccessStatsVO getAccessStats();

    /**
     * 今日全站 PV
     *
     * @return 次数
     */
    long countTodayPV();

    /**
     * 近 7 天每天全站 PV（供仪表盘趋势图）
     *
     * @return [{date: java.sql.Date, count: n}]
     */
    List<Map<String, Object>> last7DaysPVTrend();

    /**
     * 今日指定文章集合的访问次数（"我的文章今日 PV"）
     *
     * @param articleIds 文章ID集合（可为空，空则返回 0）
     * @return 次数
     */
    long countTodayPVByArticleIds(List<Long> articleIds);

    /**
     * 近 7 天指定文章集合每天访问次数
     *
     * @param articleIds 文章ID集合（可为空，空则返回空列表）
     * @return [{date: java.sql.Date, count: n}]
     */
    List<Map<String, Object>> pvTrendByArticleIds(List<Long> articleIds);
}
