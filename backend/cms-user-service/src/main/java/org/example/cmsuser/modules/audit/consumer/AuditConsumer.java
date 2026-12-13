package org.example.cmsuser.modules.audit.consumer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmscontracts.event.AuditMessage;
import org.example.cmsuser.common.config.RabbitMQConfig;
import org.example.cmsuser.integration.interaction.InteractionNotifyGateway;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 审计通知消费者（阶段 4.4-C，从主站迁移）。
 *
 * <p>监听 audit.queue，审核员下架文章/禁用评论/删除评论时异步创建通知。
 * 4.4-C 先迁移+默认关；4.4-D 切流时打开（主站同名关掉）。</p>
 *
 * <p>规则 35：消费者必须自己吞异常，避免"抛异常 → 重投 → 再抛"风暴。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "cms.user.consumers-enabled", havingValue = "true")
public class AuditConsumer {

    private final InteractionNotifyGateway interactionNotifyGateway;

    /**
     * 处理审计消息并创建通知
     *
     * @param message 审计消息体（type/targetUserId/articleId/auditorNickname/articleTitle/reason）
     */
    @RabbitListener(queues = RabbitMQConfig.AUDIT_QUEUE, containerFactory = "rabbitListenerContainerFactory")
    public void handleAudit(AuditMessage message) {
        try {
            log.info("收到审计消息: type={}, targetUserId={}, articleId={}",
                    message.getType(), message.getTargetUserId(), message.getArticleId());
            interactionNotifyGateway.notifyAuditResult(
                    message.getType(),
                    message.getTargetUserId(),
                    message.getArticleId(),
                    message.getAuditorNickname(),
                    message.getArticleTitle(),
                    message.getReason());
        } catch (Exception e) {
            log.error("处理审计消息失败: type={}, targetUserId={}, err={}",
                    message.getType(), message.getTargetUserId(), e.getMessage(), e);
        }
    }
}
