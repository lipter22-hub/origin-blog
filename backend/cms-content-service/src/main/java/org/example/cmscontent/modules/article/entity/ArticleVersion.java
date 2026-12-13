package org.example.cmscontent.modules.article.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 文章版本历史实体
 * <p>
 * 每次保存/发布文章时自动创建版本快照，支持版本列表查看、内容预览和一键回滚。
 * version 字段从 1 开始递增，由服务层在保存时自动计算。
 * </p>
 */
@Data
@TableName("cms_article_version")
public class ArticleVersion {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联的文章ID */
    private Long articleId;

    /** 版本时的标题 */
    private String title;

    /** 版本时的正文（HTML） */
    private String content;

    /** 版本时的 Markdown 原文 */
    private String contentMarkdown;

    /** 版本号（从 1 递增） */
    private Integer version;

    /** 变更备注（如"手动保存""发布""自动保存"等） */
    private String changeNote;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}
