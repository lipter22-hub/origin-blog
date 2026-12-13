package org.example.cmsadmin.integration.user;

import org.example.cmsadmin.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

/**
 * 访问统计内部接口 Feign 客户端（阶段 4.6）。
 *
 * <p>`cms_access_log` 归 user-service；statistics 页通过本接口取数，
 * 不再跨服务直读该表（数据隔离的最后一条跨域读表收口）。</p>
 */
@FeignClient(name = "cms-user-service", contextId = "statisticsClient")
public interface StatisticsClient {

    /**
     * 今日全站 PV
     *
     * @return 次数
     */
    @GetMapping("/internal/statistics/today-pv")
    Result<Long> todayPv();

    /**
     * 今日全站 UV
     *
     * @return 去重 IP 数
     */
    @GetMapping("/internal/statistics/today-uv")
    Result<Long> todayUv();

    /**
     * 全站总 PV
     *
     * @return 次数
     */
    @GetMapping("/internal/statistics/total-pv")
    Result<Long> totalPv();

    /**
     * 今日跳出率
     *
     * @return 百分比
     */
    @GetMapping("/internal/statistics/today-bounce-rate")
    Result<Double> todayBounceRate();

    /**
     * 指定日期 PV
     *
     * @param date yyyy-MM-dd
     * @return 次数
     */
    @GetMapping("/internal/statistics/pv")
    Result<Integer> pvByDate(@RequestParam("date") String date);

    /**
     * 指定日期 UV
     *
     * @param date yyyy-MM-dd
     * @return 去重 IP 数
     */
    @GetMapping("/internal/statistics/uv")
    Result<Integer> uvByDate(@RequestParam("date") String date);

    /**
     * 来源分布
     *
     * @return [{source, count}]
     */
    @GetMapping("/internal/statistics/source-distribution")
    Result<List<Map<String, Object>>> sourceDistribution();

    /**
     * 热门页面 Top10
     *
     * @return [{page_url, views}]
     */
    @GetMapping("/internal/statistics/hot-pages")
    Result<List<Map<String, Object>>> hotPages();

    /**
     * 近 7 天 PV 趋势
     *
     * @return [{date, count}]
     */
    @GetMapping("/internal/statistics/last-7-days-pv-trend")
    Result<List<Map<String, Object>>> last7DaysPvTrend();

    /**
     * 今日指定文章集合的 PV
     *
     * @param ids 逗号分隔文章 ID
     * @return 次数
     */
    @GetMapping("/internal/statistics/today-pv-by-articles")
    Result<Long> todayPvByArticles(@RequestParam("ids") String ids);

    /**
     * 近 7 天指定文章集合 PV 趋势
     *
     * @param ids 逗号分隔文章 ID
     * @return [{date, count}]
     */
    @GetMapping("/internal/statistics/pv-trend-by-articles")
    Result<List<Map<String, Object>>> pvTrendByArticles(@RequestParam("ids") String ids);
}
