package org.example.cmscontent.modules.article.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.util.List;

@Data
@TableName("cms_article")
@Schema(description = "文章实体")
public class Article {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;
    private String summary;
    /** AI 摘要标记：1=由通义千问自动生成，0=手动填写或为空 */
    private Integer summaryAi;
    private String content;
    /** Markdown 原文（Markdown 编辑模式下保存的原始文本，富文本模式下为 null） */
    private String contentMarkdown;
    /** AI 审核风险等级：LOW/MEDIUM/HIGH（异步 AI 审核后写入） */
    private String aiRisk;
    private String cover;
    private Long categoryId;
    private Long authorId;
    private String authorName;
    /** 作者头像快照（冗余列：避免 JOIN cms_user，内容域独立部署后不再跨库） */
    private String authorAvatar;
    private Integer views;
    private Integer likes;
    /** 收藏数 */
    private Integer favorites;
    private Integer isTop;
    private Integer status;      // 0草稿 1发布 2下架
    /** 定时发布时间：为 NULL 则立即发布，非 NULL 则为计划发布时间 */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime scheduledPublishTime;
    private Integer userTop;  // 0未置顶 1置顶   用户自己的文章置顶情况

    /** 最后操作的审核员ID，NULL=未被审核干预 */
    private Long auditorId;

    /** 评论数（冗余字段，评论增删/禁用/启用时同步更新，避免列表查询时每行子查询 COUNT） */
    private Integer commentCount;

    /** 评论数同步时间（事件消费幂等/防乱序；见 cms-common-outbox 的 CommentCountChangedEvent） */
    private LocalDateTime commentCountSyncedAt;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime publishTime;

    @TableField(fill = FieldFill.INSERT)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;

    /** 标签ID列表（前端传入，非数据库字段，由 Controller 处理后写入 cms_article_tag 关联表） */
    @TableField(exist = false)
    private List<Long> tagIds;

    @TableLogic
    private Integer deleted;
}

