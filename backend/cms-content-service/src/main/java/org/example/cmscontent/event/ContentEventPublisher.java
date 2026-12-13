package org.example.cmscontent.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmscommon.outbox.OutboxWriter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 内容域事件发布器（Step 3：随内容域从主站迁移）
 *
 * <p>
 * 与主站的 {@code EventPublisher} 职责相同：把事件对象序列化成 JSON，写进当前服务的
 * {@code outbox} 表（由共享 relay 可靠投递到 MQ）。放在内容域本地而不是 common 模块，
 * 是因为它依赖本服务的 {@link OutboxWriter} + ObjectMapper，属于服务内基础设施；
 * 将来若有更多服务需要，再抽到 common-outbox 统一（已登记为后续优化）。
 * </p>
 *
 * <h3>事务语义</h3>
 * <ul>
 *   <li>调用方已有事务：加入该事务（REQUIRED），业务回滚则事件一起回滚</li>
 *   <li>调用方没有事务：新开短事务只写 outbox（如文章阅读事件）</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ContentEventPublisher {

    private final OutboxWriter outboxWriter;
    private final ObjectMapper objectMapper;

    /**
     * 发布一条事件（写入 outbox，由 relay 异步投递）
     *
     * @param eventType  事件类型（如 ARTICLE_SNAPSHOT_CHANGED）
     * @param exchange   RabbitMQ exchange
     * @param routingKey 路由键
     * @param event      事件对象（序列化为 JSON）
     * @return outbox 事件 ID（消费端幂等键）
     */
    @Transactional
    public String publish(String eventType, String exchange, String routingKey, Object event) {
        String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            // 序列化失败属编码错误：直接抛出，让业务回滚，避免发出坏事件
            throw new IllegalStateException("事件序列化失败: " + eventType, e);
        }
        String eventId = outboxWriter.append(eventType, exchange, routingKey, payload);
        log.debug("事件已写入 outbox: type={}, eventId={}", eventType, eventId);
        return eventId;
    }
}
