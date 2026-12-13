package org.example.cmsuser.modules.audit.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 审核记录实体，映射 cms_audit_log 表
 * <p>
 * 每次审核员对文章或评论执行审核操作时写入一条记录，
 * 用于追溯审核历史：谁在什么时候对什么内容做了什么操作及原因
 * </p>
 */
@Data
@TableName("cms_audit_log")
@Schema(description = "审核记录实体")
public class AuditLog {

    /** 主键ID，自增 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 事件ID（消费端幂等键；来自 AMQP messageId，唯一索引） */
    private String eventId;

    /** 审核目标类型：ARTICLE-文章，COMMENT-评论 */
    private String targetType;

    /** 审核目标ID（文章ID或评论ID） */
    private Long targetId;

    /** 审核员用户ID */
    private Long auditorId;

    /** 审核员用户名（冗余字段，避免每次查询都联表） */
    private String auditorName;

    /** 操作类型：OFFLINE-下架，DISABLE-禁用，ENABLE-启用，DELETE-删除 */
    private String action;

    /** 审核原因/备注（审核员填写的违规原因或说明） */
    private String reason;

    /** 操作时间 */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}