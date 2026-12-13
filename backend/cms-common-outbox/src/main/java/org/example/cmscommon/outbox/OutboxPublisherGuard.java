package org.example.cmscommon.outbox;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.InitializingBean;

/**
 * outbox 发布守卫：启动时校验 RabbitMQ 是否具备"可靠投递"所需配置
 *
 * <h3>为什么要有它</h3>
 * <p>
 * outbox relay 依赖 publisher confirm 判断"消息真的到 broker 了"。
 * 如果服务忘了配（或用了自定义 RabbitTemplate 但没开 mandatory），relay 会把
 * <b>没投出去的消息标记成已投递</b> —— 这正是 Step 1 实测踩过的静默丢事件。
 * 这类配置缺失很难在代码评审时发现，所以做成启动强校验：<b>缺了直接起不来</b>。
 * </p>
 *
 * <h3>校验内容</h3>
 * <ol>
 *   <li>publisher confirm = CORRELATED（relay 用 {@code CorrelationData#getFuture()} 等 ack）</li>
 *   <li>publisher returns = true（配合 mandatory 检测"exchange 在但无队列绑定"）</li>
 *   <li>把 RabbitTemplate 的 mandatory 强制设为 true（自定义 template bean 不受
 *       {@code spring.rabbitmq.template.mandatory} 配置影响）</li>
 * </ol>
 *
 * <h3>对应配置</h3>
 * <pre>
 *   spring.rabbitmq.publisher-confirm-type: correlated
 *   spring.rabbitmq.publisher-returns: true
 *   spring.rabbitmq.template.mandatory: true
 * </pre>
 */
@Slf4j
public class OutboxPublisherGuard implements InitializingBean {

    private final ConnectionFactory connectionFactory;
    private final RabbitTemplate rabbitTemplate;

    public OutboxPublisherGuard(ConnectionFactory connectionFactory, RabbitTemplate rabbitTemplate) {
        this.connectionFactory = connectionFactory;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Override
    public void afterPropertiesSet() {
        check(connectionFactory);
        // 自定义 RabbitTemplate bean 不会应用 spring.rabbitmq.template.mandatory，这里统一补上
        rabbitTemplate.setMandatory(true);
        log.info("outbox 发布守卫通过：publisher-confirm=CORRELATED, publisher-returns=true, mandatory=true");
    }

    /**
     * 校验连接工厂是否开启了 relay 所需的可靠投递配置
     *
     * <p>包内可见，便于单测直接调用。</p>
     *
     * @param connectionFactory Spring AMQP 连接工厂
     * @throws IllegalStateException 配置不满足 outbox 可靠投递要求
     */
    static void check(ConnectionFactory connectionFactory) {
        if (connectionFactory instanceof CachingConnectionFactory caching) {
            // Spring AMQP 暴露的是两个布尔判断（没有直接 getConfirmType）：
            //   isPublisherConfirms()       = 是否开启了 confirm（NONE 时为 false）
            //   isSimplePublisherConfirms() = 是否是 SIMPLE 模式
            if (!caching.isPublisherConfirms()) {
                throw new IllegalStateException("""
                        cms.outbox 已启用，但 RabbitMQ publisher confirm 未开启。
                        outbox relay 必须等待 broker 确认才能安全地把事件标记为已投递，
                        否则会静默丢事件。请配置：
                          spring.rabbitmq.publisher-confirm-type: correlated
                          spring.rabbitmq.publisher-returns: true
                          spring.rabbitmq.template.mandatory: true
                        """);
            }
            if (caching.isSimplePublisherConfirms()) {
                throw new IllegalStateException("""
                        cms.outbox 已启用，但 publisher confirm 是 SIMPLE 模式。
                        relay 通过 CorrelationData#getFuture() 等 ack，只有 CORRELATED 模式支持。
                        请配置：
                          spring.rabbitmq.publisher-confirm-type: correlated
                        """);
            }
            if (!caching.isPublisherReturns()) {
                throw new IllegalStateException("""
                        cms.outbox 已启用，但 spring.rabbitmq.publisher-returns 未开启。
                        没有 returns，relay 无法发现"exchange 存在但没有队列绑定"的消息，
                        这些消息会被误标成已投递。请配置：
                          spring.rabbitmq.publisher-returns: true
                        """);
            }
            return;
        }
        // 非 CachingConnectionFactory（如自定义包装）：无法校验，只能告警
        log.warn("outbox 发布守卫无法校验自定义 ConnectionFactory 类型: {}（请自行确认 publisher confirm/returns 已开启）",
                connectionFactory.getClass().getName());
    }
}
