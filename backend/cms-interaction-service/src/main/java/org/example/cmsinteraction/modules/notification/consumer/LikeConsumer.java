package org.example.cmsinteraction.modules.notification.consumer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsinteraction.common.config.RabbitMQConfig;
import org.example.cmsinteraction.modules.notification.service.NotificationService;
import org.example.cmscontracts.event.LikeMessage;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/**
 * 点赞消息消费者（Step 2b-2：从文章模块搬到通知模块）
 *
 * <h3>为什么搬家</h3>
 * <p>
 * 原位置 {@code modules.article.consumer.LikeConsumer} 里注入了 {@code NotificationService}，
 * 等于"内容域的包依赖交互域" —— 拆服务后 content-service 会拖上通知逻辑。
 * 消费者属于<b>消费方（交互域）</b>：消息由内容域发出，通知逻辑就该住在通知模块。
 * </p>
 * <p>
 * 随之把消息体 {@code LikeMessage} 从 {@code modules.article.dto} 移到
 * {@code cms-api-contracts}（跨模块消息体必须放公共模块，否则依赖成环）。
 * </p>
 *
 * <h3>通知域自己的规则（不动）</h3>
 * <ul>
 *   <li>点赞通知按 (接收人, 文章, type=3, 未读) 去重</li>
 *   <li>取消点赞只删未读通知，已读的历史记录保留</li>
 *   <li>通知变更后推 WebSocket</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "cms.interaction.consumers-enabled", havingValue = "true")
public class LikeConsumer {

    private final NotificationService notificationService;

    /**
     * 消费点赞/取消点赞消息
     *
     * @param message 点赞消息（articleId / liker / author / unlike 标记）
     */
    @RabbitListener(queues = RabbitMQConfig.LIKE_QUEUE, containerFactory = "rabbitListenerContainerFactory")
    public void handleLike(LikeMessage message) {
        if (message.isUnlike()) {
            log.info("收到取消点赞消息: articleId={}, liker={}", message.getArticleId(), message.getLikerNickname());
            notificationService.removeLikeNotification(message.getAuthorUserId(), message.getArticleId());
        } else {
            log.info("收到点赞消息: articleId={}, liker={}, author={}",
                    message.getArticleId(), message.getLikerNickname(), message.getAuthorUserId());
            notificationService.upsertLikeNotification(message.getAuthorUserId(), message.getArticleId(),
                    message.getLikerNickname(), message.getArticleTitle());
        }
    }
}