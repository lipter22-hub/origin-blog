package org.example.cmsadmin.modules.dashboard.service.Impl;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.integration.interaction.InteractionGateway;
import org.example.cmsadmin.modules.article.dto.DashboardContentStatsDTO;
import org.example.cmsadmin.integration.content.ContentGateway;
import org.example.cmsadmin.modules.dashboard.service.DashboardService;
import org.example.cmsadmin.modules.dashboard.vo.DashboardStatsVO;

import org.example.cmsadmin.modules.statistics.service.AccessStatisticsService;
import org.example.cmsadmin.integration.user.UserDomainGateway;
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
 * 仪表盘统计服务（纯组合层）
 *
 * <h3>Step 2b-4：从"直查各域表"改成"调各域服务"</h3>
 * <p>
 * 改写前它通过 {@code DashboardMapper} 直接 SQL 查 cms_article / cms_user / cms_notification /
 * cms_announcement / cms_access_log。拆服务后内容表搬走这条 SQL 必坏，所以：
 * </p>
 * <ul>
 *   <li>文章相关：{@code ArticleService.getDashboardContentStats(...)}（一次拿全，避免拆服务后多次远程调用）</li>
 *   <li>用户数：{@code UserService.countAll()}</li>
 *   <li>未读通知：{@code NotificationService.countUnread(userId)}</li>
 *   <li>公告数：{@code AnnouncementService.countActive()}</li>
 *   <li>PV/访问趋势：{@code AccessStatisticsService}（统计域只读 cms_access_log）</li>
 * </ul>
 * <p>
 * 本类不再有任何 Mapper/XML，拆服务后它天然是 BFF 的组合逻辑。
 * </p>
 *
 * <h3>顺带修复 2 个 PV bug</h3>
 * <ul>
 *   <li>{@code getTodayPV} 原来查的是『用户总数』→ 改为今日访问日志行数</li>
 *   <li>{@code getMyTodayPV} 原来查的是『我的文章数』→ 改为「我的文章今日被访问次数」</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final ContentGateway contentGateway;
    private final UserDomainGateway userDomainGateway;
    private final InteractionGateway interactionGateway;
    
    private final AccessStatisticsService accessStatisticsService;

    @Override
    public DashboardStatsVO getDashboardStats() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        Long userId = userPrincipal.getId();
        String role = userPrincipal.getRole();

        DashboardStatsVO vo = new DashboardStatsVO();

        if ("admin".equals(role)) {
            // 管理员：全局统计
            DashboardContentStatsDTO content = contentGateway.getDashboardContentStats(null);
            vo.setTotalArticles(content.getTotalArticles());
            vo.setTotalUsers(userDomainGateway.countUsers());
            vo.setTodayPV(accessStatisticsService.countTodayPV());
            vo.setUnreadNotifications(interactionGateway.unreadNotificationCount(userId));
            vo.setTotalAnnouncements(interactionGateway.countActiveAnnouncements());
            vo.setArticleTrend(buildTrendData(content.getArticleTrend()));
            vo.setVisitTrend(buildTrendData(accessStatisticsService.last7DaysPVTrend()));
        } else {
            // 普通用户/编辑：个人统计
            DashboardContentStatsDTO content = contentGateway.getDashboardContentStats(userId);
            vo.setTotalArticles(content.getTotalArticles());
            vo.setTotalUsers(0L); // 普通用户不展示用户总数
            vo.setUnreadNotifications(interactionGateway.unreadNotificationCount(userId));

            List<Long> articleIds = content.getArticleIds() == null
                    ? Collections.emptyList() : content.getArticleIds();
            vo.setTodayPV(accessStatisticsService.countTodayPVByArticleIds(articleIds));

            vo.setArticleTrend(buildTrendData(content.getArticleTrend()));
            vo.setVisitTrend(buildTrendData(accessStatisticsService.pvTrendByArticleIds(articleIds)));
        }

        return vo;
    }

    /**
     * 构建近 7 天趋势数据（补全缺失日期，数值为 0）
     *
     * @param raw 数据行：[{date: <java.sql.Date|LocalDate|String>, count: n}]
     * @return 趋势数据（dates + values）
     */
    private DashboardStatsVO.TrendData buildTrendData(List<Map<String, Object>> raw) {
        List<String> allDates = new ArrayList<>();
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(6);
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            allDates.add(date.toString());
        }

        // 类型兼容：不同驱动/查询可能返回 java.sql.Date / LocalDate / String（避免强转 ClassCastException）
        Map<String, Integer> valueMap = (raw == null ? Collections.<Map<String, Object>>emptyList() : raw).stream()
                .filter(m -> m.get("date") != null && m.get("count") != null)
                .collect(Collectors.toMap(
                        m -> normalizeDateKey(m.get("date")),
                        m -> ((Number) m.get("count")).intValue(),
                        (v1, v2) -> v1
                ));

        List<Integer> values = new ArrayList<>();
        for (String date : allDates) {
            values.add(valueMap.getOrDefault(date, 0));
        }

        DashboardStatsVO.TrendData trend = new DashboardStatsVO.TrendData();
        trend.setDates(allDates);
        trend.setValues(values);
        return trend;
    }

    /**
     * 把日期值规整成 yyyy-MM-dd 字符串（兼容 java.sql.Date / LocalDate / String / Timestamp）
     *
     * @param date 原始日期值
     * @return yyyy-MM-dd
     */
    private String normalizeDateKey(Object date) {
        if (date instanceof java.sql.Date sqlDate) {
            return sqlDate.toLocalDate().toString();
        }
        if (date instanceof LocalDate localDate) {
            return localDate.toString();
        }
        if (date instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime().toLocalDate().toString();
        }
        String text = date.toString();
        return text.length() > 10 ? text.substring(0, 10) : text;
    }
}
