package org.example.cmscontent.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 内容域 MQ 声明（Step 1 骨架）
 *
 * <h3>谁声明什么（AMQP 分工）</h3>
 * <ul>
 *   <li><b>生产者</b>声明 exchange（本类）—— 内容域只发事件，不关心谁消费</li>
 *   <li><b>消费者</b>声明自己的 queue + binding —— 这样服务之间不互相依赖部署顺序</li>
 * </ul>
 *
 * <h3>为什么必须显式声明 exchange</h3>
 * <p>
 * 实测踩过：不声明 exchange 时，{@code convertAndSend} 在默认配置下<b>不会抛异常</b>
 * （消息被 broker 静默丢弃，channel 才异步报错），outbox 会误标"已投递"——这正是
 * outbox 要防的"事件丢失"。修法是两层：这里声明 exchange；relay 侧用 publisher confirms
 * 确认 broker 真的收下（见 {@code OutboxRelay}）。
 * </p>
 */
@Configuration
public class ContentRabbitConfig {

    /** 内容域事件 exchange（topic：routing key 形如 article.published） */
    public static final String CONTENT_EXCHANGE = "cms.content.exchange";

    /** 路由键：文章发布 */
    public static final String RK_ARTICLE_PUBLISHED = "article.published";

    /** 路由键：文章更新 */
    public static final String RK_ARTICLE_UPDATED = "article.updated";

    /** 路由键：文章删除 */
    public static final String RK_ARTICLE_DELETED = "article.deleted";

    /** 路由键：点赞（通知域消费） */
    public static final String RK_ARTICLE_LIKED = "article.liked";

    /** 路由键：阅读（阅读历史域消费） */
    public static final String RK_ARTICLE_READ = "article.read";

    /** 路由键：审核结果（审计/通知域消费） */
    public static final String RK_ARTICLE_AUDITED = "article.audited";

    /**
     * 内容域事件 exchange（durable：broker 重启后仍在）
     *
     * @return topic exchange
     */
    @Bean
    public TopicExchange contentExchange() {
        return new TopicExchange(CONTENT_EXCHANGE, true, false);
    }

    // ==================================================================
    // A1（2026-11-16）：关注关系投影队列
    //   发布方：交互域 follow 模块（outbox → follow.changed.exchange）
    //   消费方：本服务 FollowChangedConsumer → followed_author 投影表
    // ==================================================================

    /** 关注变更 exchange（与主站 RabbitMQConfig 中声明的一致，durable 幂等声明） */
    public static final String FOLLOW_CHANGED_EXCHANGE = "follow.changed.exchange";

    /** 本服务专属队列（队列名带服务前缀，避免与其他服务抢占） */
    public static final String FOLLOW_CHANGED_QUEUE = "content.follow.changed.queue";

    /** 关注变更 routing key */
    public static final String FOLLOW_CHANGED_ROUTING_KEY = "follow.changed";

    /**
     * 关注变更 exchange
     *
     * @return topic exchange
     */
    @Bean
    public TopicExchange followChangedExchange() {
        return new TopicExchange(FOLLOW_CHANGED_EXCHANGE, true, false);
    }

    /**
     * 关注变更队列（内容域投影专用）
     *
     * @return 持久化队列
     */
    @Bean
    public Queue followChangedQueue() {
        return QueueBuilder.durable(FOLLOW_CHANGED_QUEUE).build();
    }

    /**
     * 绑定：follow.changed.exchange --follow.changed--> content.follow.changed.queue
     *
     * @return 绑定关系
     */
    @Bean
    public Binding followChangedBinding() {
        return BindingBuilder.bind(followChangedQueue())
                .to(followChangedExchange())
                .with(FOLLOW_CHANGED_ROUTING_KEY);
    }

    // ==================================================================
    // 消费者基础设施：JSON 消息转换器 + 监听容器工厂
    // ==================================================================

    /**
     * JSON 消息转换器：outbox relay 投递的是 UTF-8 JSON 字节（content-type=application/json），
     * 监听端必须用 Jackson 转换器才能反序列化成事件 DTO（默认 SimpleMessageConverter 会给你 byte[]）。
     *
     * @return Jackson 消息转换器
     */
    @Bean
    public Jackson2JsonMessageConverter rabbitMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    /**
     * 监听容器工厂（显式命名为 Boot 默认名，覆盖自动配置）
     *
     * <p>
     * 必须设 `defaultRequeueRejected=false`：否则消费者抛异常时会重投，
     * 形成「异常 → 重投 → 再异常」风暴（CLAUDE 规则 35）。
     * </p>
     *
     * @param connectionFactory RabbitMQ 连接工厂
     * @param converter         JSON 消息转换器
     * @return 监听容器工厂
     */
    @Bean(name = "rabbitListenerContainerFactory")
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory, Jackson2JsonMessageConverter converter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(converter);
        factory.setDefaultRequeueRejected(false);
        return factory;
    }
    // ==================================================================
    // Step 3D-1：内容域作为「发布方」需要的 exchange 声明
    //   取值/参数必须与主站 RabbitMQConfig 完全一致（durable、type），
    //   否则声明冲突会 PRECONDITION_FAILED(406)。
    //   注意：这里【只声明 exchange】，不声明队列/绑定（消费方职责）。
    // ==================================================================

    /**
     * 点赞通知 exchange（与主站一致：Direct）
     *
     * @return direct exchange
     */
    @Bean
    public DirectExchange likeExchange() {
        return new DirectExchange(ContentMqConstants.LIKE_EXCHANGE);
    }

    /**
     * 审计通知 exchange（与主站一致：Direct）
     *
     * @return direct exchange
     */
    @Bean
    public DirectExchange contentAuditExchange() {
        return new DirectExchange(ContentMqConstants.AUDIT_EXCHANGE);
    }

    /**
     * 文章阅读事件 exchange（与主站一致：Direct）
     *
     * @return direct exchange
     */
    @Bean
    public DirectExchange articleReadExchange() {
        return new DirectExchange(ContentMqConstants.ARTICLE_READ_EXCHANGE);
    }

    /**
     * 文章快照事件 exchange（与主站一致：Topic，durable=true、autoDelete=false）
     *
     * @return topic exchange
     */
    @Bean
    public TopicExchange articleSnapshotExchange() {
        return new TopicExchange(ContentMqConstants.ARTICLE_SNAPSHOT_EXCHANGE, true, false);
    }

    /**
     * 审计日志 exchange（与主站一致：Direct；消费者在审计域/主站）
     *
     * @return direct exchange
     */
    @Bean
    public DirectExchange auditLogExchange() {
        return new DirectExchange(ContentMqConstants.AUDIT_LOG_EXCHANGE);
    }}
