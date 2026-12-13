package org.example.cmsinteraction.modules.comment.consumer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsinteraction.common.config.RabbitMQConfig;
import org.example.cmsinteraction.modules.comment.mapper.ArticleSnapshotMapper;
import org.example.cmscontracts.event.ArticleSnapshotChangedEvent;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/**
 * 文章快照消费者：维护交互域 cms_article_snapshot 读模型（A2，2026-11-16）
 *
 * <h3>为什么交互域要自己存文章标题</h3>
 * <p>
 * 评论列表展示、评论通知都需要文章标题/作者ID。拆服务后交互域不能读
 * {@code cms_article}，也不能在写路径同步调内容域 —— 改为内容域发事件、
 * 交互域异步投影（CQRS 读模型，与 A1 的 followed_author 同一套路）。
 * </p>
 *
 * <h3>容错</h3>
 * <ul>
 *   <li>UPSERT/DELETE 天然幂等；重复投递无副作用</li>
 *   <li>异常吞掉并记日志：不能抛回 broker（默认 requeue 会造成重投风暴，CLAUDE 规则 35）</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "cms.interaction.consumers-enabled", havingValue = "true")
public class ArticleSnapshotConsumer {

    private final ArticleSnapshotMapper articleSnapshotMapper;

    /**
     * 消费文章快照变更事件
     *
     * @param event     快照事件
     * @param messageId AMQP messageId（= outbox eventId，用于排障追踪）
     */
    @RabbitListener(queues = RabbitMQConfig.ARTICLE_SNAPSHOT_QUEUE,
            containerFactory = "rabbitListenerContainerFactory")
    public void onArticleSnapshotChanged(ArticleSnapshotChangedEvent event,
                                         @Header(name = AmqpHeaders.MESSAGE_ID, required = false) String messageId) {
        try {
            if (event == null || event.getArticleId() == null) {
                log.warn("文章快照事件字段不完整，忽略: eventId={}", messageId);
                return;
            }
            if (event.isDeleted()) {
                articleSnapshotMapper.deleteSnapshot(event.getArticleId());
                log.info("文章快照已删除: articleId={}, eventId={}", event.getArticleId(), messageId);
                return;
            }
            articleSnapshotMapper.upsert(event.getArticleId(), event.getTitle(),
                    event.getAuthorId(), event.getStatus(), event.getOccurredAtMillis());
            log.info("文章快照已刷新: articleId={}, title={}, status={}, eventId={}",
                    event.getArticleId(), event.getTitle(), event.getStatus(), messageId);
        } catch (Exception e) {
            // 消费失败不抛回 broker（避免 requeue 风暴）
            log.error("处理文章快照事件失败: eventId={}", messageId, e);
        }
    }
}