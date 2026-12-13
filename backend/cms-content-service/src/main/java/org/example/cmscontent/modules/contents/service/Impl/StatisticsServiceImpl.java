package org.example.cmscontent.modules.contents.service.Impl;

import lombok.RequiredArgsConstructor;
import org.example.cmscontent.modules.contents.mapper.StatisticsMapper;
import org.example.cmscontent.modules.contents.service.StatisticsService;
import org.example.cmscontent.modules.contents.vo.ContentStatsVO;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StatisticsServiceImpl implements StatisticsService {

    private final StatisticsMapper statisticsMapper;

    @Override
    public ContentStatsVO getContentStats() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        Long userId = userPrincipal.getId();
        String role = userPrincipal.getRole();

        if ("admin".equals(role)) {
            return buildAdminContentStats();
        } else {
            return buildEditorContentStats(userId);
        }
    }

    private ContentStatsVO buildAdminContentStats() {
        ContentStatsVO vo = new ContentStatsVO();

        Map<String, Object> summary = statisticsMapper.getArticleSummary();
        Number totalArticles = (Number) summary.getOrDefault("totalArticles", 0L);
        vo.setTotalArticles(totalArticles.longValue());

        Number totalViews = (Number) summary.getOrDefault("totalViews", 0L);
        vo.setTotalViews(totalViews.longValue());

        Number avgViews = (Number) summary.get("avgViews");
        vo.setAvgViews(avgViews != null ? avgViews.doubleValue() : 0.0);

        vo.setMonthlyArticles(statisticsMapper.getMonthlyArticleCount());

        List<Map<String, Object>> trendRaw = statisticsMapper.getLast30DaysTrend();
        ContentStatsVO.TrendData trendData = new ContentStatsVO.TrendData();
        List<String> dates = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        LocalDate today = LocalDate.now();
        Map<String, Integer> dateCountMap = trendRaw.stream()
                .collect(Collectors.toMap(
                        m -> m.get("date").toString(),
                        m -> ((Number) m.get("count")).intValue()
                ));
        for (int i = 29; i >= 0; i--) {
            String date = today.minusDays(i).toString();
            dates.add(date);
            counts.add(dateCountMap.getOrDefault(date, 0));
        }
        trendData.setDates(dates);
        trendData.setCounts(counts);
        vo.setTrendData(trendData);

        List<Map<String, Object>> categoryRaw = statisticsMapper.getCategoryStats();
        List<ContentStatsVO.CategoryStats> categoryStats = categoryRaw.stream()
                .map(m -> {
                    ContentStatsVO.CategoryStats cs = new ContentStatsVO.CategoryStats();
                    cs.setName(m.get("name") != null ? m.get("name").toString() : "未分类");
                    cs.setValue(((Number) m.get("value")).intValue());
                    return cs;
                })
                .collect(Collectors.toList());
        vo.setCategoryData(categoryStats);

        List<Map<String, Object>> topRaw = statisticsMapper.getTopArticles();
        List<ContentStatsVO.TopArticleVO> topArticles = topRaw.stream()
                .map(m -> {
                    ContentStatsVO.TopArticleVO ta = new ContentStatsVO.TopArticleVO();
                    ta.setId(((Number) m.get("id")).longValue());
                    ta.setTitle(m.get("title").toString());
                    ta.setViews(((Number) m.get("views")).intValue());
                    ta.setCategoryName(m.get("categoryName") != null ? m.get("categoryName").toString() : "未分类");
                    ta.setAuthorName(m.get("authorName") != null ? m.get("authorName").toString() : "未知");
                    return ta;
                })
                .collect(Collectors.toList());
        vo.setTopArticles(topArticles);

        List<Map<String, Object>> statusRaw = statisticsMapper.getArticleStatusBreakdown();
        List<ContentStatsVO.StatusBreakdown> statusList = statusRaw.stream()
                .map(m -> {
                    ContentStatsVO.StatusBreakdown sb = new ContentStatsVO.StatusBreakdown();
                    sb.setName(m.get("name").toString());
                    sb.setValue(((Number) m.get("value")).intValue());
                    return sb;
                })
                .collect(Collectors.toList());
        vo.setStatusData(statusList);

        List<Map<String, Object>> avgRaw = statisticsMapper.getCategoryAvgViews();
        List<ContentStatsVO.CategoryAvgViews> avgList = avgRaw.stream()
                .map(m -> {
                    ContentStatsVO.CategoryAvgViews av = new ContentStatsVO.CategoryAvgViews();
                    av.setName(m.get("name") != null ? m.get("name").toString() : "未分类");
                    av.setValue(((Number) m.get("value")).intValue());
                    return av;
                })
                .collect(Collectors.toList());
        vo.setCategoryAvgData(avgList);

        return vo;
    }

    private ContentStatsVO buildEditorContentStats(Long userId) {
        ContentStatsVO vo = new ContentStatsVO();

        Map<String, Object> summary = statisticsMapper.getEditorArticleSummary(userId);
        Number totalArticles = (Number) summary.getOrDefault("totalArticles", 0L);
        vo.setTotalArticles(totalArticles.longValue());

        Number totalViews = (Number) summary.getOrDefault("totalViews", 0L);
        vo.setTotalViews(totalViews.longValue());

        Number avgViews = (Number) summary.get("avgViews");
        vo.setAvgViews(avgViews != null ? avgViews.doubleValue() : 0.0);

        vo.setMonthlyArticles(statisticsMapper.getEditorMonthlyArticleCount(userId));

        List<Map<String, Object>> trendRaw = statisticsMapper.getEditorLast30DaysTrend(userId);
        ContentStatsVO.TrendData trendData = new ContentStatsVO.TrendData();
        List<String> dates = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        LocalDate today = LocalDate.now();
        Map<String, Integer> dateCountMap = trendRaw.stream()
                .collect(Collectors.toMap(
                        m -> m.get("date").toString(),
                        m -> ((Number) m.get("count")).intValue()
                ));
        for (int i = 29; i >= 0; i--) {
            String date = today.minusDays(i).toString();
            dates.add(date);
            counts.add(dateCountMap.getOrDefault(date, 0));
        }
        trendData.setDates(dates);
        trendData.setCounts(counts);
        vo.setTrendData(trendData);

        List<Map<String, Object>> categoryRaw = statisticsMapper.getEditorCategoryStats(userId);
        List<ContentStatsVO.CategoryStats> categoryStats = categoryRaw.stream()
                .map(m -> {
                    ContentStatsVO.CategoryStats cs = new ContentStatsVO.CategoryStats();
                    cs.setName(m.get("name") != null ? m.get("name").toString() : "未分类");
                    cs.setValue(((Number) m.get("value")).intValue());
                    return cs;
                })
                .collect(Collectors.toList());
        vo.setCategoryData(categoryStats);

        List<Map<String, Object>> topRaw = statisticsMapper.getEditorTopArticles(userId);
        List<ContentStatsVO.TopArticleVO> topArticles = topRaw.stream()
                .map(m -> {
                    ContentStatsVO.TopArticleVO ta = new ContentStatsVO.TopArticleVO();
                    ta.setId(((Number) m.get("id")).longValue());
                    ta.setTitle(m.get("title").toString());
                    ta.setViews(((Number) m.get("views")).intValue());
                    ta.setCategoryName(m.get("categoryName") != null ? m.get("categoryName").toString() : "未分类");
                    ta.setAuthorName(m.get("authorName") != null ? m.get("authorName").toString() : "未知");
                    return ta;
                })
                .collect(Collectors.toList());
        vo.setTopArticles(topArticles);

        List<Map<String, Object>> statusRaw = statisticsMapper.getEditorArticleStatusBreakdown(userId);
        List<ContentStatsVO.StatusBreakdown> statusList = statusRaw.stream()
                .map(m -> {
                    ContentStatsVO.StatusBreakdown sb = new ContentStatsVO.StatusBreakdown();
                    sb.setName(m.get("name").toString());
                    sb.setValue(((Number) m.get("value")).intValue());
                    return sb;
                })
                .collect(Collectors.toList());
        vo.setStatusData(statusList);

        List<Map<String, Object>> avgRaw = statisticsMapper.getEditorCategoryAvgViews(userId);
        List<ContentStatsVO.CategoryAvgViews> avgList = avgRaw.stream()
                .map(m -> {
                    ContentStatsVO.CategoryAvgViews av = new ContentStatsVO.CategoryAvgViews();
                    av.setName(m.get("name") != null ? m.get("name").toString() : "未分类");
                    av.setValue(((Number) m.get("value")).intValue());
                    return av;
                })
                .collect(Collectors.toList());
        vo.setCategoryAvgData(avgList);

        return vo;
    }
}