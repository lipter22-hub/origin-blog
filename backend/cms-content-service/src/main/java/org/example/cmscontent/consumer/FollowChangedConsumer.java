package org.example.cmscontent.consumer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmscontent.config.ContentRabbitConfig;
import org.example.cmscontent.mapper.FollowedAuthorMapper;
import org.example.cmscontracts.event.FollowChangedEvent;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

/**
 * 关注关系变更消费者：维护内容域 followed_author 投影表（A1，2026-11-16）
 *
 * <h3>为什么内容域要自己存一份关注关系</h3>
 * <p>
 * 关注流查询（orderBy=followed）最终由内容域执行：它需要"当前用户关注了哪些作者"。
 * 拆服务后内容域不能读 `cms_user_follow`（交互域表），也不能在读路径上同步调交互域。
 * 所以交互域发事件、内容域异步投影 —— 这就是 CQRS 读模型。
 * </p>
 *
 * <h3>幂等与容错</h3>
 * <ul>
 *   <li>关注=UPSERT、取关=DELETE，重复投递天然幂等（不需要 event_id 表）</li>
 *   <li>异常一律 catch 吞掉并记日志：不能抛回 broker（否则会 requeue 风暴，见 CLAUDE 规则 35）</li>
 *   <li>eventId 记录在日志里方便追踪（messageId 由共享 outbox relay 写入）</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FollowChangedConsumer {

    private final FollowedAuthorMapper followedAuthorMapper;

    /**
     * 消费关注变更事件
     *
     * @param event     关注变更事件
     * @param messageId AMQP messageId（= outbox eventId，用于排障追踪）
     */
    @RabbitListener(queues = ContentRabbitConfig.FOLLOW_CHANGED_QUEUE,
            containerFactory = "rabbitListenerContainerFactory")
    public void onFollowChanged(FollowChangedEvent event,
                                @Header(name = AmqpHeaders.MESSAGE_ID, required = false) String messageId) {
        try {
            if (event == null || event.getFollowerId() == null || event.getAuthorId() == null) {
                log.warn("关注变更事件字段不完整，忽略: eventId={}", messageId);
                return;
            }
            if (event.isFollowing()) {
                followedAuthorMapper.upsert(event.getFollowerId(), event.getAuthorId(),
                        event.getOccurredAtMillis());
                log.info("关注投影已写入: follower={}, author={}, eventId={}",
                        event.getFollowerId(), event.getAuthorId(), messageId);
            } else {
                followedAuthorMapper.delete(event.getFollowerId(), event.getAuthorId());
                log.info("关注投影已删除: follower={}, author={}, eventId={}",
                        event.getFollowerId(), event.getAuthorId(), messageId);
            }
        } catch (Exception e) {
            // 消费失败不能抛回 broker（默认 requeue 会造成重投风暴）
            log.error("处理关注变更事件失败: eventId={}", messageId, e);
        }
    }
}
