package org.example.cmscontent.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmscommon.web.security.UserPrincipal;
import org.example.cmscontent.config.ContentMqConstants;
import org.example.cmscontracts.event.AuditLogEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * 内容域审计事件发布器（Step 3D-1：从主站 AuditEventPublisher 迁移）
 *
 * <h3>链路</h3>
 * <pre>
 * 文章下架（同一事务）
 *   → outbox(AUDIT_LOG)
 *   → relay（messageId = eventId）
 *   → 审计域 AuditLogConsumer 写 cms_audit_log（event_id 唯一索引幂等）
 * </pre>
 *
 * <h3>为什么从 SecurityContext 取审核员</h3>
 * <p>
 * 审计要记录"谁操作的"。这里统一从登录态取审核员信息并快照进事件，
 * 避免每个调用点重复写这段逻辑，也避免消费端再查用户。
 * </p>
 *
 * <h3>与主站版本的关系</h3>
 * <p>
 * 主站 {@code AuditEventPublisher} 仍在（评论/审计等还在主站）。内容域版本：
 * 依赖 {@link ContentEventPublisher}（outbox）+ {@link ContentMqConstants}（exchange 名），
 * 其余逻辑与主站保持一致。两处重复是迁移期现象，4.3/4.4 后可抽到公共模块统一。
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ContentAuditEventPublisher {

    private final ContentEventPublisher eventPublisher;

    /**
     * 记录一条审计操作（发事件，由审计域落库）
     *
     * @param targetType 审计目标类型：ARTICLE / COMMENT
     * @param targetId   审计目标ID
     * @param action     操作：OFFLINE / DISABLE / ENABLE / DELETE
     * @param reason     审核原因
     * @throws BusinessException 未登录时抛出（与主站旧行为一致）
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
                ContentMqConstants.AUDIT_LOG_EXCHANGE,
                ContentMqConstants.AUDIT_LOG_ROUTING_KEY,
                event);
        log.debug("审计事件已发布: type={}, targetId={}, action={}", targetType, targetId, action);
    }
}
