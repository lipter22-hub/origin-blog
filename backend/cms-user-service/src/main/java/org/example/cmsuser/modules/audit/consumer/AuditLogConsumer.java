package org.example.cmsuser.modules.audit.consumer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsuser.common.config.RabbitMQConfig;
import org.example.cmsuser.modules.audit.entity.AuditLog;
import org.example.cmsuser.modules.audit.mapper.AuditLogMapper;
import org.example.cmscontracts.event.AuditLogEvent;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 审计日志消费者（Step 2b-3）
 *
 * <h3>为什么存在</h3>
 * <p>
 * 内容域（文章下架）和交互域（评论禁用/删除）不再直接写 {@code cms_audit_log}，
 * 改为发 {@link AuditLogEvent}。审计域自己消费落库 —— 审计写入失败不再拖垮业务事务，
 * 审计域将来独立部署也不用改发布方的代码。
 * </p>
 *
 * <h3>幂等</h3>
 * <p>
 * 共享 relay 把 outbox 的 {@code eventId} 写入 AMQP {@code messageId}，本消费者把它存进
 * {@code cms_audit_log.event_id}（唯一索引）。重复投递 → 唯一键冲突 → 直接忽略，
 * 不会产生重复审计记录。
 * </p>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "cms.user.consumers-enabled", havingValue = "true")
@RequiredArgsConstructor
public class AuditLogConsumer {

    private final AuditLogMapper auditLogMapper;

    /**
     * 消费审计事件，写入审计日志表
     *
     * @param event     审计事件
     * @param messageId AMQP messageId（= outbox eventId，幂等键）
     */
    @RabbitListener(queues = RabbitMQConfig.AUDIT_LOG_QUEUE,
            containerFactory = "rabbitListenerContainerFactory")
    public void onAuditLog(AuditLogEvent event,
                           @Header(name = AmqpHeaders.MESSAGE_ID, required = false) String messageId) {
        if (event == null || event.getTargetId() == null) {
            return;
        }
        try {
            AuditLog logEntity = new AuditLog();
            logEntity.setEventId(messageId);
            logEntity.setTargetType(event.getTargetType());
            logEntity.setTargetId(event.getTargetId());
            logEntity.setAction(event.getAction());
            logEntity.setReason(event.getReason());
            logEntity.setAuditorId(event.getAuditorId());
            logEntity.setAuditorName(event.getAuditorName());
            logEntity.setCreateTime(LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(event.getOccurredAtMillis()), ZoneId.systemDefault()));
            auditLogMapper.insert(logEntity);
            log.debug("审计日志已写入: type={}, targetId={}, action={}",
                    event.getTargetType(), event.getTargetId(), event.getAction());
        } catch (DuplicateKeyException e) {
            // 重复投递：event_id 唯一索引挡掉，正常现象
            log.debug("审计事件重复投递，已忽略: messageId={}", messageId);
        } catch (Exception e) {
            // 规则 35：消费者自己吞异常，避免重投风暴
            log.error("处理审计事件失败: type={}, targetId={}, err={}",
                    event.getTargetType(), event.getTargetId(), e.getMessage(), e);
        }
    }
}
