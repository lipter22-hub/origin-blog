package org.example.cmsadmin.modules.ai.consumer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.config.RabbitMQConfig;
import org.example.cmsadmin.common.mq.AiAuditMessage;
import org.example.cmsadmin.modules.ai.service.AiAuditService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * AI 审核任务消费者
 *
 * <h3>它存在的意义：解开 comment ↔ ai 的循环依赖</h3>
 * <p>
 * <b>改前</b>（有环）：
 * </p>
 * <pre>
 * CommentServiceImpl ──直接调──> AiAuditService      (comment → ai)
 * AiAuditServiceImpl ──写回──> CommentService         (ai → comment)
 * CmsTools          ──查数据──> CommentService        (ai → comment)
 * </pre>
 * <p>
 * 这条环在单体里靠 {@code @Lazy} 才启动得起来（否则 Spring 报
 * {@code BeanCurrentlyInCreationException}，见 G33）；拆成微服务后会变成
 * <b>interaction-service ↔ ai-service 互相调用</b>，比 bean 环难拆得多。
 * </p>
 * <p>
 * <b>改后</b>（单向）：
 * </p>
 * <pre>
 * CommentServiceImpl ──发消息──> [ai.audit.queue] ──消费──> AiAuditService
 * AiAuditServiceImpl ──写回──> CommentService         (ai → comment，返回结果给表的主人)
 * </pre>
 * <p>
 * 评论模块从此<b>不认识</b> {@code AiAuditService} 这个类型，只知道"发一条审核消息"。
 * </p>
 *
 * <h3>两个实现要点</h3>
 * <ol>
 *   <li><b>整个方法体包在 try/catch 里</b>：即使漏了异常也不会让消息无限重投
 *       （虽然容器工厂已经设了 {@code defaultRequeueRejected=false} 做第二道保险）。</li>
 *   <li><b>审核是幂等的</b>：结果是覆盖写 {@code ai_risk} / {@code sentiment}，
 *       同一条消息被重复消费也不会把数据弄脏 —— 这一点让"至少一次投递"变得安全。</li>
 * </ol>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiAuditConsumer {

    private final AiAuditService aiAuditService;

    /**
     * 消费 AI 审核任务
     *
     * @param message 任务消息（场景 + 动作 + 目标ID）
     */
    @RabbitListener(queues = RabbitMQConfig.AI_AUDIT_QUEUE,
            containerFactory = "rabbitListenerContainerFactory")
    public void handle(AiAuditMessage message) {
        if (message == null || message.getTargetId() == null) {
            log.warn("收到无效的 AI 审核消息，忽略: {}", message);
            return;
        }
        try {
            if (AiAuditMessage.SCENE_COMMENT.equals(message.getScene())) {
                if (AiAuditMessage.ACTION_SENTIMENT.equals(message.getAction())) {
                    log.info("收到评论情感分析任务: commentId={}", message.getTargetId());
                    aiAuditService.analyzeSentiment(message.getTargetId());
                } else {
                    log.info("收到评论审核任务: commentId={}", message.getTargetId());
                    aiAuditService.auditComment(message.getTargetId());
                }
            } else if (AiAuditMessage.SCENE_ARTICLE.equals(message.getScene())) {
                log.info("收到文章审核任务: articleId={}", message.getTargetId());
                aiAuditService.auditArticle(message.getTargetId());
            } else {
                log.warn("未知场景，忽略: scene={}, targetId={}", message.getScene(), message.getTargetId());
            }
        } catch (Exception e) {
            // 审核是"尽力而为"：失败只记日志，不能让消息重投形成风暴
            log.error("AI 审核任务处理失败: scene={}, action={}, targetId={}",
                    message.getScene(), message.getAction(), message.getTargetId(), e);
        }
    }
}
