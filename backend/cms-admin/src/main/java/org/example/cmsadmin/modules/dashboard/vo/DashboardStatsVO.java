package org.example.cmsadmin.modules.dashboard.vo;

import lombok.Data;
import java.util.List;

@Data
public class DashboardStatsVO {
    private Long totalArticles;          // 文章总数
    private Long totalUsers;             // 用户总数
    private Long todayPV;                // 今日访问量（PV）
    private Long unreadNotifications;    // 未读通知数
    private Long totalAnnouncements;     // 公告总数
    private TrendData visitTrend;        // 近7天访问趋势
    private TrendData articleTrend;      // 近7天文章发布趋势

    @Data
    public static class TrendData {
        private List<String> dates;
        private List<Integer> values;
    }
}