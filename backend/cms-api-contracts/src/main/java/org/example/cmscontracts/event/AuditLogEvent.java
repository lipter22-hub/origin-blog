package org.example.cmscontracts.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 审计日志事件（Step 2b-3）
 *
 * <h3>为什么改成事件</h3>
 * <p>
 * 以前文章/评论模块直接调 {@code AuditLogService.record(...)} 写 {@code cms_audit_log}：
 * 内容是"内容域/交互域直接写审计域的表"。审计域未来要独立（user-service），
 * 这种同步写会变成跨进程强依赖，且审计写入失败会拖垮业务事务。
 * </p>
 *
 * <h3>归属</h3>
 * <p>发布方 = 内容域（文章下架）/ 交互域（评论禁用/删除）；消费方 = 审计域。</p>
 *
 * <h3>幂等</h3>
 * <p>
 * outbox relay 会把 outbox 的 {@code eventId} 写进 AMQP 的 {@code messageId}，
 * 消费端从消息头取到后写入 {@code cms_audit_log.event_id}（唯一索引）→ 重复投递被数据库挡掉。
 * </p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuditLogEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 审计目标类型：ARTICLE / COMMENT */
    private String targetType;

    /** 审计目标 ID（文章ID / 评论ID） */
    private Long targetId;

    /** 操作：OFFLINE / DISABLE / ENABLE / DELETE */
    private String action;

    /** 审核原因/备注 */
    private String reason;

    /** 操作人（审核员）ID */
    private Long auditorId;

    /** 操作人昵称（快照，避免消费端再查用户） */
    private String auditorName;

    /** 操作发生时间（epoch millis） */
    private long occurredAtMillis;
}
