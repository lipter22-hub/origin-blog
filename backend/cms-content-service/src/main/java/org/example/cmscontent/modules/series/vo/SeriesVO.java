package org.example.cmscontent.modules.series.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系列视图对象（用户端 + 管理端共用）
 */
@Data
public class SeriesVO {
    /** 系列ID */
    private Long id;
    /** 作者ID */
    private Long authorId;
    /** 作者昵称 */
    private String authorName;
    /** 作者头像 */
    private String authorAvatar;
    /** 系列名称 */
    private String title;
    /** 系列简介 */
    private String description;
    /** 封面图URL */
    private String cover;
    /** 排序 */
    private Integer sort;
    /** 文章数 */
    private Integer articleCount;
    /** 系列中的文章列表（仅 detail 查询时填充） */
    private List<ArticleBrief> articles;
    /** 当前文章在系列中的导航信息（仅 prevNext 查询时填充） */
    private SeriesNav nav;
    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
    /** 更新时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;

    /**
     * 系列文章简要信息
     */
    @Data
    public static class ArticleBrief {
        private Long id;
        private String title;
        private Integer sort;
    }

    /**
     * 系列导航信息（上一篇/下一篇）
     */
    @Data
    public static class SeriesNav {
        private Long seriesId;
        private String seriesTitle;
        private Integer totalCount;
        private Integer currentIndex;
        private ArticleBrief prev;
        private ArticleBrief next;
    }
}
