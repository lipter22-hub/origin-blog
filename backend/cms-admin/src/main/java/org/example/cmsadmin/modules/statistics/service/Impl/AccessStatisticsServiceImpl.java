package org.example.cmsadmin.modules.statistics.service.Impl;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.modules.article.dto.EditorArticleStatsDTO;
import org.example.cmsadmin.integration.content.ContentGateway;
import org.example.cmsadmin.integration.user.StatisticsGateway;
import org.example.cmsadmin.modules.statistics.service.AccessStatisticsService;
import org.example.cmsadmin.modules.statistics.vo.AccessStatsVO;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 访问统计服务实现（统计域）
 *
 * <h3>Step 2b-4 改动</h3>
 * <p>
 * 编辑视角以前直接查 {@code cms_article}（6 条 SQL，含 JOIN {@code cms_user}），
 * 拆服务后必坏。现在改为调 {@code ArticleService.getEditorArticleStats(userId)}：
 * 数值口径与旧 SQL 完全一致（文章数含草稿/下架、本月按 create_time、总阅读量 SUM(views)、Top10 按 views），
 * 只是数据来源从"跨域 SQL"变成"内容域服务"。
 * </p>
 */
@Service
@RequiredArgsConstructor
public class AccessStatisticsServiceImpl implements AccessStatisticsService {

    private final StatisticsGateway statisticsGateway;
    private final ContentGateway contentGateway;

    @Override
    public AccessStatsVO getAccessStats() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        Long userId = userPrincipal.getId();
        String role = userPrincipal.getRole();

        if ("admin".equals(role)) {
            return buildAdminStats();
        }
        return buildEditorStats(userId);
    }

    @Override
    public long countTodayPV() {
        Long pv = statisticsGateway.todayPv();
        return pv == null ? 0L : pv;
    }

    @Override
    public List<Map<String, Object>> last7DaysPVTrend() {
        return statisticsGateway.last7DaysPvTrend();
    }

    @Override
    public long countTodayPVByArticleIds(List<Long> articleIds) {
        if (articleIds == null || articleIds.isEmpty()) {
            return 0L;
        }
        Long pv = statisticsGateway.todayPvByArticles(articleIds);
        return pv == null ? 0L : pv;
    }

    @Override
    public List<Map<String, Object>> pvTrendByArticleIds(List<Long> articleIds) {
        if (articleIds == null || articleIds.isEmpty()) {
            return Collections.emptyList();
        }
        return statisticsGateway.pvTrendByArticles(articleIds);
    }

    /**
     * 管理员视角：全站流量（只读 cms_access_log）
     */
    private AccessStatsVO buildAdminStats() {
        AccessStatsVO vo = new AccessStatsVO();

        vo.setTodayPV(statisticsGateway.todayPv());
        vo.setTodayUV(statisticsGateway.todayUv());
        vo.setTotalPV(statisticsGateway.totalPv());
        vo.setBounceRate(statisticsGateway.todayBounceRate());

        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(6);
        List<String> dates = new ArrayList<>();
        List<Integer> pvList = new ArrayList<>();
        List<Integer> uvList = new ArrayList<>();
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            dates.add(date.toString());
            pvList.add(statisticsGateway.pvByDate(date.toString()));
            uvList.add(statisticsGateway.uvByDate(date.toString()));
        }
        AccessStatsVO.TrendData trend = new AccessStatsVO.TrendData();
        trend.setDates(dates);
        trend.setPv(pvList);
        trend.setUv(uvList);
        vo.setTrendData(trend);

        List<Map<String, Object>> sourceRaw = statisticsGateway.sourceDistribution();
        List<AccessStatsVO.SourceStats> sourceList = sourceRaw.stream().map(m -> {
            AccessStatsVO.SourceStats s = new AccessStatsVO.SourceStats();
            s.setName((String) m.get("source"));
            s.setValue(((Number) m.get("count")).intValue());
            return s;
        }).collect(Collectors.toList());
        vo.setSourceData(sourceList);

        List<Map<String, Object>> hotRaw = statisticsGateway.hotPages();
        List<AccessStatsVO.HotPageVO> hotPages = hotRaw.stream().map(m -> {
            AccessStatsVO.HotPageVO hp = new AccessStatsVO.HotPageVO();
            hp.setUrl((String) m.get("page_url"));
            hp.setViews(((Number) m.get("views")).intValue());
            hp.setTitle((String) m.get("page_url"));
            return hp;
        }).collect(Collectors.toList());
        vo.setHotPages(hotPages);

        return vo;
    }

    /**
     * 编辑视角：自己的文章统计（数据来自内容域服务，口径与原 SQL 一致）
     */
    private AccessStatsVO buildEditorStats(Long userId) {
        AccessStatsVO vo = new AccessStatsVO();
        EditorArticleStatsDTO stats = contentGateway.getEditorArticleStats(userId);

        // 历史字段语义：今日 PV ← 文章数；今日 UV ← 本月文章数；总 PV ← 总阅读量（保持前端展示口径不变）
        vo.setTodayPV(stats.getArticleCount());
        vo.setTodayUV(stats.getMonthlyCount());
        vo.setTotalPV(stats.getTotalViews());
        vo.setBounceRate(0.0);

        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(6);
        Map<String, Integer> dateCountMap = stats.getTrend() == null ? Collections.emptyMap()
                : stats.getTrend().stream()
                .collect(Collectors.toMap(
                        m -> String.valueOf(m.get("date")),
                        m -> ((Number) m.get("count")).intValue(),
                        (a, b) -> a));
        List<String> dates = new ArrayList<>();
        List<Integer> pvList = new ArrayList<>();
        List<Integer> uvList = new ArrayList<>();
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            String dateStr = date.toString();
            dates.add(dateStr);
            pvList.add(dateCountMap.getOrDefault(dateStr, 0));
            uvList.add(0);
        }
        AccessStatsVO.TrendData trend = new AccessStatsVO.TrendData();
        trend.setDates(dates);
        trend.setPv(pvList);
        trend.setUv(uvList);
        vo.setTrendData(trend);

        List<Map<String, Object>> categoryRaw = stats.getCategoryDistribution() == null
                ? Collections.emptyList() : stats.getCategoryDistribution();
        List<AccessStatsVO.SourceStats> sourceList = categoryRaw.stream().map(m -> {
            AccessStatsVO.SourceStats s = new AccessStatsVO.SourceStats();
            s.setName(m.get("name") != null ? m.get("name").toString() : "未分类");
            s.setValue(((Number) m.get("value")).intValue());
            return s;
        }).collect(Collectors.toList());
        vo.setSourceData(sourceList);

        List<Map<String, Object>> topRaw = stats.getTopArticles() == null
                ? Collections.emptyList() : stats.getTopArticles();
        List<AccessStatsVO.HotPageVO> hotPages = topRaw.stream().map(m -> {
            AccessStatsVO.HotPageVO hp = new AccessStatsVO.HotPageVO();
            hp.setTitle(m.get("title") != null ? m.get("title").toString() : "");
            hp.setUrl(m.get("title") != null ? m.get("title").toString() : "");
            hp.setViews(((Number) m.get("views")).intValue());
            return hp;
        }).collect(Collectors.toList());
        vo.setHotPages(hotPages);

        return vo;
    }
}
