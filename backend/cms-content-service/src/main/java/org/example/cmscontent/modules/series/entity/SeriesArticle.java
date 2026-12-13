package org.example.cmscontent.modules.series.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系列-文章关联实体
 * <p>
 * UNIQUE KEY uk_series_article (series_id, article_id) 防止同一文章重复加入同一系列
 * </p>
 */
@Data
@TableName("cms_series_article")
public class SeriesArticle {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 系列ID */
    private Long seriesId;

    /** 文章ID */
    private Long articleId;

    /** 在系列中的排序（数值越小越靠前） */
    private Integer sort;

    /** 添加时间 */
    private LocalDateTime createTime;
}
