package org.example.cmscontent.modules.series.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 文章系列/专栏实体
 * <p>
 * 一个系列包含多篇文章，由作者创建和管理。
 * article_count 为冗余字段，文章增删时同步更新。
 * </p>
 */
@Data
@TableName("cms_series")
public class Series {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 作者ID（系列创建者） */
    private Long authorId;

    /** 系列名称 */
    private String title;

    /** 系列简介 */
    private String description;

    /** 封面图URL */
    private String cover;

    /** 排序（数值越小越靠前） */
    private Integer sort;

    /** 文章数（冗余字段，增删时通过 setSql 原子更新） */
    private Integer articleCount;

    @TableField(fill = FieldFill.INSERT)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
