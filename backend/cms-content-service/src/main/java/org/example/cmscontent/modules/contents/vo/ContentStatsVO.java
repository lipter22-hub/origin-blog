package org.example.cmscontent.modules.contents.vo;

import lombok.Data;
import java.util.List;

@Data
public class ContentStatsVO {
    private Long totalArticles;          // 文章总数
    private Long totalViews;             // 总阅读量
    private Double avgViews;             // 平均阅读量
    private Long monthlyArticles;        // 本月发布文章数
    private TrendData trendData;         // 近30天发布趋势
    private List<CategoryStats> categoryData;  // 分类文章占比
    private List<TopArticleVO> topArticles;   // 阅读量 TOP10
    private List<StatusBreakdown> statusData;     // 文章状态分布（草稿/发布/下架）
    private List<CategoryAvgViews> categoryAvgData;  // 分类平均阅读量

    @Data
    public static class TrendData {
        private List<String> dates;
        private List<Integer> counts;
    }

    @Data
    public static class CategoryStats {
        private String name;
        private Integer value;
    }

    @Data
    public static class TopArticleVO {
        private Long id;
        private String title;
        private Integer views;
        private String categoryName;
        private String authorName;
    }

    @Data
    public static class StatusBreakdown {
        private String name;
        private Integer value;
    }

    @Data
    public static class CategoryAvgViews {
        private String name;
        private Integer value;
    }
}