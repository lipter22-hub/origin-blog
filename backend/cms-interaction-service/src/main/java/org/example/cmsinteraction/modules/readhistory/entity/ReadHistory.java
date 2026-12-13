package org.example.cmsinteraction.modules.readhistory.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户阅读历史实体，映射 cms_read_history 表
 * <p>
 * 用户每次访问文章详情页时异步写入一条记录，用于"最近阅读"功能
 * </p>
 */
@Data
@TableName("cms_read_history")
public class ReadHistory {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 文章ID */
    private Long articleId;

    /** 文章标题快照（读时快照：交互域查询不再 JOIN cms_article） */
    private String articleTitle;

    /** 文章封面快照（读时快照，可为空） */
    private String articleCover;

    /** 阅读时间（精确到秒用于去重） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime readTime;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}
