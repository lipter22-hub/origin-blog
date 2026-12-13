package org.example.cmsinteraction.common.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmscommon.outbox.OutboxWriter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 事件发布器（事务性发件箱的统一入口）
 *
 * <h3>职责</h3>
 * <p>
 * 把事件对象序列化成 JSON，写进当前服务的 {@code outbox} 表（由 relay 可靠投递到 MQ）。
 * 业务代码只关心"发什么事件"，不关心 outbox 表结构 / 序列化 / 投递细节。
 * </p>
 *
 * <h3>事务语义（重要）</h3>
 * <ul>
 *   <li>调用方<b>已有事务</b>：加入该事务（{@code REQUIRED}），业务回滚则事件一起回滚</li>
 *   <li>调用方<b>没有事务</b>（如文章详情页的"阅读记录"）：这里新开一个短事务，
 *       只写 outbox 一行；即使业务后续异常，事件也已经可靠落库（阅读记录本身不是强一致数据）</li>
 * </ul>
 * <p>
 * ⚠️ 注意：没有事务的调用方使用本方法会多一次事务提交；高频路径请评估（阅读事件已接受此成本）。
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EventPublisher {

    private final OutboxWriter outboxWriter;
    private final ObjectMapper objectMapper;

    /**
     * 发布一条事件（写入 outbox，由 relay 异步投递）
     *
     * @param eventType  事件类型（消费端按它分发，如 COMMENT_COUNT_CHANGED）
     * @param exchange   RabbitMQ exchange
     * @param routingKey 路由键
     * @param event      事件对象（会序列化成 JSON）
     * @return outbox 事件 ID（消费端幂等键）
     */
    @Transactional
    public String publish(String eventType, String exchange, String routingKey, Object event) {
        String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            // 序列化失败属于编码错误：直接抛出，让业务回滚，避免发出坏事件
            throw new IllegalStateException("事件序列化失败: " + eventType, e);
        }
        String eventId = outboxWriter.append(eventType, exchange, routingKey, payload);
        log.debug("事件已写入 outbox: type={}, eventId={}", eventType, eventId);
        return eventId;
    }
}
