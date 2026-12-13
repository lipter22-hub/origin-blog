package org.example.cmsinteraction.modules.report.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 内容举报实体，映射 cms_report 表
 * <p>
 * 用户在前端举报违规文章/评论后写入一条记录，
 * 管理员在后台审核处理：标记已处理或驳回
 * </p>
 */
@Data
@TableName("cms_report")
@Schema(description = "内容举报实体")
public class Report {

    /** 主键ID，自增 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 举报人用户ID */
    private Long reporterId;

    /** 举报目标类型：ARTICLE-文章，COMMENT-评论 */
    private String targetType;

    /** 举报目标ID（文章ID或评论ID） */
    private Long targetId;

    /** 举报原因 */
    private String reason;

    /** 处理状态：0-待处理，1-已处理，2-已驳回 */
    private Integer status;

    /** 处理结果备注（管理员填写） */
    private String handleResult;

    /** 处理人ID（管理员用户ID） */
    private Long handlerId;

    /** 举报时间 */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    /** 处理时间 */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;

    /** 逻辑删除 */
    @TableLogic
    private Integer deleted;
}
