package org.example.cmsinteraction.modules.readhistory.consumer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsinteraction.common.config.RabbitMQConfig;
import org.example.cmsinteraction.modules.readhistory.service.ReadHistoryService;
import org.example.cmscontracts.event.ArticleReadEvent;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/**
 * 文章阅读事件消费者（Step 2b-2）
 *
 * <h3>为什么存在</h3>
 * <p>
 * 以前文章详情页在文章模块里同步调 {@code ReadHistoryService.recordRead(...)}（内容域写交互域的表），
 * 而且阅读历史查询还要 JOIN {@code cms_article}（交互域读内容域的表）—— 双向跨域。
 * 改成本事件后：
 * </p>
 * <pre>
 *   文章模块 { 详情页读一次 → outbox(ARTICLE_READ) }
 *     → relay 投递 → 本消费者写 cms_read_history（含标题/封面快照）
 *   历史查询只读自己的表，不再 JOIN 内容域
 * </pre>
 *
 * <h3>幂等</h3>
 * <p>
 * {@code cms_read_history} 有 UNIQUE(user_id, article_id, read_time)，
 * 同一秒重复投递会被唯一键挡掉（服务层静默忽略）→ 重复消费无副作用。
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "cms.interaction.consumers-enabled", havingValue = "true")
public class ArticleReadConsumer {

    private final ReadHistoryService readHistoryService;

    /**
     * 消费文章阅读事件，写入阅读历史
     *
     * @param event 阅读事件（含文章标题/封面快照）
     */
    @RabbitListener(queues = RabbitMQConfig.ARTICLE_READ_QUEUE,
            containerFactory = "rabbitListenerContainerFactory")
    public void onArticleRead(ArticleReadEvent event) {
        if (event == null || event.getUserId() == null || event.getArticleId() == null) {
            return;
        }
        try {
            LocalDateTime readAt = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(event.getReadAtMillis()), ZoneId.systemDefault());
            readHistoryService.recordRead(
                    event.getUserId(), event.getArticleId(),
                    event.getTitle(), event.getCover(), readAt);
            log.debug("阅读历史已记录: userId={}, articleId={}", event.getUserId(), event.getArticleId());
        } catch (Exception e) {
            // 规则 35：消费者自己吞异常，阅读历史失败不能影响其它消息
            log.error("记录阅读历史失败: userId={}, articleId={}, err={}",
                    event.getUserId(), event.getArticleId(), e.getMessage(), e);
        }
    }
}