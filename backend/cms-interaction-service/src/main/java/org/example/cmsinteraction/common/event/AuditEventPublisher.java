package org.example.cmsinteraction.common.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsinteraction.common.config.RabbitMQConfig;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmscommon.web.security.UserPrincipal;
import org.example.cmscontracts.event.AuditLogEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * 审计事件发布器（Step 2b-3）
 *
 * <h3>为什么有它</h3>
 * <p>
 * 以前内容域/交互域直接调审计域的 {@code AuditLogService.record(...)} 写 {@code cms_audit_log}。
 * 改成事件后，业务方只需要"说清楚发生了什么"，由审计域自己落库：
 * </p>
 * <pre>
 *   业务事务 { 业务表变更 + outbox(AUDIT_LOG) }   ← 原子
 *     → relay 投递（messageId = outbox eventId）
 *     → 审计域 AuditLogConsumer 写 cms_audit_log（event_id 唯一索引幂等）
 * </pre>
 *
 * <h3>为什么保留 SecurityContext 读取</h3>
 * <p>
 * 审计要记录"谁操作的"。这里统一从登录态取审核员信息并快照进事件，
 * 避免每个调用点重复写这段逻辑，也避免消费端再去查用户。
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditEventPublisher {

    private final EventPublisher eventPublisher;

    /**
     * 记录一条审计操作（发事件，由审计域落库）
     *
     * @param targetType 审计目标类型：ARTICLE / COMMENT
     * @param targetId   审计目标ID
     * @param action     操作：OFFLINE / DISABLE / ENABLE / DELETE
     * @param reason     审核原因
     * @throws BusinessException 未登录时抛出（与旧 AuditLogService 行为一致）
     */
    public void record(String targetType, Long targetId, String action, String reason) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal auditor)) {
            throw new BusinessException("用户未登录，无法记录审核操作");
        }
        AuditLogEvent event = new AuditLogEvent(
                targetType,
                targetId,
                action,
                reason,
                auditor.getId(),
                auditor.getNickname(),
                System.currentTimeMillis());
        eventPublisher.publish(
                "AUDIT_LOG",
                RabbitMQConfig.AUDIT_LOG_EXCHANGE,
                RabbitMQConfig.AUDIT_LOG_ROUTING_KEY,
                event);
        log.debug("审计事件已发布: type={}, targetId={}, action={}", targetType, targetId, action);
    }
}
