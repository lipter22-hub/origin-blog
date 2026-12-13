package org.example.cmsuser.internal.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsuser.modules.statistics.mapper.StatisticsAccessLogMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 内部访问统计接口（阶段 4.6，仅内网 HMAC 调用）。
 *
 * <p>`cms_access_log` 归 user-service；admin 的 statistics 页不再跨库直读，
 * 改为通过本接口取数（这也是数据隔离前必须收口的最后一条跨服务读表）。</p>
 */
@RestController
@RequestMapping("/internal/statistics")
@RequiredArgsConstructor
public class InternalStatisticsController {

    private final StatisticsAccessLogMapper statisticsAccessLogMapper;

    /**
     * 今日全站 PV
     *
     * @return 次数
     */
    @GetMapping("/today-pv")
    public Result<Long> todayPv() {
        return Result.success(statisticsAccessLogMapper.getTodayPV());
    }

    /**
     * 今日全站 UV
     *
     * @return 去重 IP 数
     */
    @GetMapping("/today-uv")
    public Result<Long> todayUv() {
        return Result.success(statisticsAccessLogMapper.getTodayUV());
    }

    /**
     * 全站总 PV
     *
     * @return 次数
     */
    @GetMapping("/total-pv")
    public Result<Long> totalPv() {
        return Result.success(statisticsAccessLogMapper.getTotalPV());
    }

    /**
     * 今日跳出率
     *
     * @return 百分比
     */
    @GetMapping("/today-bounce-rate")
    public Result<Double> todayBounceRate() {
        return Result.success(statisticsAccessLogMapper.getTodayBounceRate());
    }

    /**
     * 指定日期 PV
     *
     * @param date yyyy-MM-dd
     * @return 次数
     */
    @GetMapping("/pv")
    public Result<Integer> pvByDate(@RequestParam("date") String date) {
        return Result.success(statisticsAccessLogMapper.getPVByDate(LocalDate.parse(date)));
    }

    /**
     * 指定日期 UV
     *
     * @param date yyyy-MM-dd
     * @return 去重 IP 数
     */
    @GetMapping("/uv")
    public Result<Integer> uvByDate(@RequestParam("date") String date) {
        return Result.success(statisticsAccessLogMapper.getUVByDate(LocalDate.parse(date)));
    }

    /**
     * 来源分布
     *
     * @return [{source, count}]
     */
    @GetMapping("/source-distribution")
    public Result<List<Map<String, Object>>> sourceDistribution() {
        return Result.success(statisticsAccessLogMapper.getSourceDistribution());
    }

    /**
     * 热门页面 Top10
     *
     * @return [{page_url, views}]
     */
    @GetMapping("/hot-pages")
    public Result<List<Map<String, Object>>> hotPages() {
        return Result.success(statisticsAccessLogMapper.getHotPages());
    }

    /**
     * 近 7 天 PV 趋势
     *
     * @return [{date, count}]
     */
    @GetMapping("/last-7-days-pv-trend")
    public Result<List<Map<String, Object>>> last7DaysPvTrend() {
        return Result.success(statisticsAccessLogMapper.selectLast7DaysPVTrend());
    }

    /**
     * 今日指定文章集合的 PV
     *
     * @param ids 逗号分隔文章 ID
     * @return 次数
     */
    @GetMapping("/today-pv-by-articles")
    public Result<Long> todayPvByArticles(@RequestParam("ids") List<Long> ids) {
        return Result.success(statisticsAccessLogMapper.countTodayPVByArticleIds(ids));
    }

    /**
     * 近 7 天指定文章集合 PV 趋势
     *
     * @param ids 逗号分隔文章 ID
     * @return [{date, count}]
     */
    @GetMapping("/pv-trend-by-articles")
    public Result<List<Map<String, Object>>> pvTrendByArticles(@RequestParam("ids") List<Long> ids) {
        return Result.success(statisticsAccessLogMapper.selectPVTrendByArticleIds(ids));
    }
}
