package org.example.cmsadmin.modules.statistics.vo;

import lombok.Data;
import java.util.List;

@Data
public class AccessStatsVO {
    private Long todayPV;
    private Long todayUV;
    private Long totalPV;
    private Double bounceRate;
    private TrendData trendData;
    private List<SourceStats> sourceData;
    private List<HotPageVO> hotPages;

    @Data
    public static class TrendData {
        private List<String> dates;
        private List<Integer> pv;
        private List<Integer> uv;
    }

    @Data
    public static class SourceStats {
        private String name;
        private Integer value;
    }

    @Data
    public static class HotPageVO {
        private String title;
        private String url;
        private Integer views;
    }
}