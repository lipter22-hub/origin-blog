package org.example.cmsadmin.integration.user;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.result.Result;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 访问统计网关（阶段 4.6）：把 user-service 内部统计接口解包成本地类型。
 *
 * <p>statistics 模块不再直连 `cms_access_log`；失败统一抛 {@link BusinessException}。</p>
 */
@Component
@RequiredArgsConstructor
public class StatisticsGateway {

    private final StatisticsClient statisticsClient;

    /**
     * 今日全站 PV
     *
     * @return 次数
     */
    public long todayPv() {
        return nullSafe(unwrap(statisticsClient.todayPv(), "查询今日PV失败"));
    }

    /**
     * 今日全站 UV
     *
     * @return 去重 IP 数
     */
    public long todayUv() {
        return nullSafe(unwrap(statisticsClient.todayUv(), "查询今日UV失败"));
    }

    /**
     * 全站总 PV
     *
     * @return 次数
     */
    public long totalPv() {
        return nullSafe(unwrap(statisticsClient.totalPv(), "查询总PV失败"));
    }

    /**
     * 今日跳出率
     *
     * @return 百分比
     */
    public Double todayBounceRate() {
        return unwrap(statisticsClient.todayBounceRate(), "查询跳出率失败");
    }

    /**
     * 指定日期 PV
     *
     * @param date yyyy-MM-dd
     * @return 次数
     */
    public Integer pvByDate(String date) {
        Integer v = unwrap(statisticsClient.pvByDate(date), "查询PV失败");
        return v == null ? 0 : v;
    }

    /**
     * 指定日期 UV
     *
     * @param date yyyy-MM-dd
     * @return 去重 IP 数
     */
    public Integer uvByDate(String date) {
        Integer v = unwrap(statisticsClient.uvByDate(date), "查询UV失败");
        return v == null ? 0 : v;
    }

    /**
     * 来源分布
     *
     * @return [{source, count}]
     */
    public List<Map<String, Object>> sourceDistribution() {
        List<Map<String, Object>> data = unwrap(statisticsClient.sourceDistribution(), "查询来源分布失败");
        return data == null ? List.of() : data;
    }

    /**
     * 热门页面 Top10
     *
     * @return [{page_url, views}]
     */
    public List<Map<String, Object>> hotPages() {
        List<Map<String, Object>> data = unwrap(statisticsClient.hotPages(), "查询热门页面失败");
        return data == null ? List.of() : data;
    }

    /**
     * 近 7 天 PV 趋势
     *
     * @return [{date, count}]
     */
    public List<Map<String, Object>> last7DaysPvTrend() {
        List<Map<String, Object>> data = unwrap(statisticsClient.last7DaysPvTrend(), "查询PV趋势失败");
        return data == null ? List.of() : data;
    }

    /**
     * 今日指定文章集合的 PV
     *
     * @param articleIds 文章 ID 集合
     * @return 次数
     */
    public long todayPvByArticles(List<Long> articleIds) {
        if (articleIds == null || articleIds.isEmpty()) {
            return 0L;
        }
        String ids = articleIds.stream().map(String::valueOf).collect(Collectors.joining(","));
        return nullSafe(unwrap(statisticsClient.todayPvByArticles(ids), "查询文章PV失败"));
    }

    /**
     * 近 7 天指定文章集合 PV 趋势
     *
     * @param articleIds 文章 ID 集合
     * @return [{date, count}]
     */
    public List<Map<String, Object>> pvTrendByArticles(List<Long> articleIds) {
        if (articleIds == null || articleIds.isEmpty()) {
            return List.of();
        }
        String ids = articleIds.stream().map(String::valueOf).collect(Collectors.joining(","));
        List<Map<String, Object>> data = unwrap(statisticsClient.pvTrendByArticles(ids), "查询文章PV趋势失败");
        return data == null ? List.of() : data;
    }

    /**
     * null Long 转 0
     *
     * @param v 值
     * @return 非空值
     */
    private long nullSafe(Long v) {
        return v == null ? 0L : v;
    }

    /**
     * 统一解包 Result
     *
     * @param result         内部接口返回
     * @param defaultMessage 失败默认信息
     * @param <T>            类型
     * @return 数据
     */
    private <T> T unwrap(Result<T> result, String defaultMessage) {
        if (result == null || result.getCode() == null || result.getCode() != 200) {
            throw new BusinessException(result != null && result.getMsg() != null ? result.getMsg() : defaultMessage);
        }
        return result.getData();
    }
}
