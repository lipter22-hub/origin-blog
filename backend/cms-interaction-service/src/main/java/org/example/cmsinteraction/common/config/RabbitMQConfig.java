package org.example.cmsinteraction.common.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    // 交换机名称
    public static final String ANNOUNCEMENT_EXCHANGE = "announcement.exchange";
    // 队列名称
    public static final String ANNOUNCEMENT_QUEUE = "announcement.queue";
    // 路由键
    public static final String ANNOUNCEMENT_ROUTING_KEY = "announcement";

    @Bean
    public DirectExchange announcementExchange() {
        return new DirectExchange(ANNOUNCEMENT_EXCHANGE);
    }

    @Bean
    public Queue announcementQueue() {
        return QueueBuilder.durable(ANNOUNCEMENT_QUEUE).build();
    }

    @Bean
    public Binding announcementBinding() {
        return BindingBuilder.bind(announcementQueue())
                .to(announcementExchange())
                .with(ANNOUNCEMENT_ROUTING_KEY);
    }

    public static final String LIKE_EXCHANGE = "like.exchange";
    public static final String LIKE_QUEUE = "like.queue";
    public static final String LIKE_ROUTING_KEY = "like";

    @Bean
    public DirectExchange likeExchange() {
        return new DirectExchange(LIKE_EXCHANGE);
    }

    @Bean
    public Queue likeQueue() {
        return QueueBuilder.durable(LIKE_QUEUE).build();
    }

    @Bean
    public Binding likeBinding() {
        return BindingBuilder.bind(likeQueue())
                .to(likeExchange())
                .with(LIKE_ROUTING_KEY);
    }

    // 评论通知交换机/队列/路由键
    public static final String COMMENT_EXCHANGE = "comment.exchange";
    public static final String COMMENT_QUEUE = "comment.queue";
    public static final String COMMENT_ROUTING_KEY = "comment";

    @Bean
    public DirectExchange commentExchange() {
        return new DirectExchange(COMMENT_EXCHANGE);
    }

    @Bean
    public Queue commentQueue() {
        return QueueBuilder.durable(COMMENT_QUEUE).build();
    }

    @Bean
    public Binding commentBinding() {
        return BindingBuilder.bind(commentQueue())
                .to(commentExchange())
                .with(COMMENT_ROUTING_KEY);
    }

    // 关注通知交换机/队列/路由键（type=7）
    public static final String FOLLOW_EXCHANGE = "follow.exchange";
    public static final String FOLLOW_QUEUE = "follow.queue";
    public static final String FOLLOW_ROUTING_KEY = "follow";

    @Bean
    public DirectExchange followExchange() {
        return new DirectExchange(FOLLOW_EXCHANGE);
    }

    @Bean
    public Queue followQueue() {
        return QueueBuilder.durable(FOLLOW_QUEUE).build();
    }

    @Bean
    public Binding followBinding() {
        return BindingBuilder.bind(followQueue())
                .to(followExchange())
                .with(FOLLOW_ROUTING_KEY);
    }

    // 审计通知交换机/队列/路由键（文章下架、评论禁用、评论删除）
    public static final String AUDIT_EXCHANGE = "audit.exchange";
    public static final String AUDIT_QUEUE = "audit.queue";
    public static final String AUDIT_ROUTING_KEY = "audit";

    @Bean
    public DirectExchange auditExchange() {
        return new DirectExchange(AUDIT_EXCHANGE);
    }

    @Bean
    public Queue auditQueue() {
        return QueueBuilder.durable(AUDIT_QUEUE).build();
    }

    @Bean
    public Binding auditBinding() {
        return BindingBuilder.bind(auditQueue())
                .to(auditExchange())
                .with(AUDIT_ROUTING_KEY);
    }

    // ==================================================================
    // 用户资料变更事件（Step 2）
    //
    // 用途：作者昵称/头像在文章上是冗余快照，用户改名后需要刷新。
    // 用户域只发事件，文章模块消费者更新快照 —— 避免 user → article 的模块循环依赖。
    // 消息体：org.example.cmscontracts.event.UserProfileChangedEvent（放在 contracts，跨服务共享）
    // 将来 content-service 独立后，队列/消费者随文章代码搬过去，exchange 与事件格式不变。
    // ==================================================================
    public static final String USER_PROFILE_EXCHANGE = "user.profile.exchange";
    public static final String USER_PROFILE_QUEUE = "user.profile.queue";
    public static final String USER_PROFILE_ROUTING_KEY = "user.profile.changed";

    /**
     * 用户资料变更 exchange
     *
     * @return direct exchange
     */
    @Bean
    public DirectExchange userProfileExchange() {
        return new DirectExchange(USER_PROFILE_EXCHANGE);
    }

    /**
     * 文章作者快照刷新队列（由 AuthorSnapshotConsumer 消费）
     *
     * @return 持久化队列
     */
    @Bean
    public Queue userProfileQueue() {
        return QueueBuilder.durable(USER_PROFILE_QUEUE).build();
    }

    /**
     * 绑定：user.profile.exchange --user.profile.changed--> user.profile.queue
     *
     * @return 绑定关系
     */
    @Bean
    public Binding userProfileBinding() {
        return BindingBuilder.bind(userProfileQueue())
                .to(userProfileExchange())
                .with(USER_PROFILE_ROUTING_KEY);
    }
    @Bean
    public Jackson2JsonMessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter());
        return template;
    }

    // 邮件通知交换机/队列/路由键
    public static final String EMAIL_EXCHANGE = "email.exchange";
    public static final String EMAIL_QUEUE = "email.queue";
    public static final String EMAIL_ROUTING_KEY = "email";

    @Bean
    public DirectExchange emailExchange() {
        return new DirectExchange(EMAIL_EXCHANGE);
    }

    @Bean
    public Queue emailQueue() {
        return QueueBuilder.durable(EMAIL_QUEUE).build();
    }

    @Bean
    public Binding emailBinding() {
        return BindingBuilder.bind(emailQueue())
                .to(emailExchange())
                .with(EMAIL_ROUTING_KEY);
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jsonMessageConverter());
        // 消费失败【不重新入队】。
        //
        // Spring AMQP 默认 defaultRequeueRejected = true：监听方法一抛异常，消息会被
        // 立刻重新投递，形成"抛异常 → 重投 → 再抛异常"的死循环，日志刷爆、CPU 打满。
        //
        // 本项目所有消费者内部都已经自己 try/catch 兜住（AI 审核失败只记日志、
        // 通知发送失败不影响主流程），所以正常情况下不会走到这里；
        // 但一旦有未捕获的异常（比如反序列化失败），必须有这道保险。
        //
        // 注：没有配死信队列，消息会被丢弃 —— 这与"审核是尽力而为"的语义一致。
        // 将来要留证据可以加 x-dead-letter-exchange。
        factory.setDefaultRequeueRejected(false);
        return factory;
    }

    // ==================== AI 审核（第 7 组：解开 comment ↔ ai 循环依赖） ====================
    //
    // 为什么需要这条队列：
    //   评论模块以前直接调 AiAuditService（comment → ai），
    //   而 AI 模块的 CmsTools 又要查评论（ai → comment），形成环。
    //   拆服务后会变成 interaction-service ↔ ai-service 互相调用。
    //   改成"评论保存后发一条消息，AI 模块消费"之后，依赖只剩单向 ai → comment。
    //
    // 消息体见 common.mq.AiAuditMessage（放在 common 而不是 ai 模块，
    // 否则评论模块就要 import ai 的包，环又回来了）。

    public static final String AI_AUDIT_EXCHANGE = "ai.audit.exchange";
    public static final String AI_AUDIT_QUEUE = "ai.audit.queue";
    public static final String AI_AUDIT_ROUTING_KEY = "ai.audit";

    @Bean
    public DirectExchange aiAuditExchange() {
        return new DirectExchange(AI_AUDIT_EXCHANGE);
    }

    @Bean
    public Queue aiAuditQueue() {
        return QueueBuilder.durable(AI_AUDIT_QUEUE).build();
    }

    @Bean
    public Binding aiAuditBinding() {
        return BindingBuilder.bind(aiAuditQueue())
                .to(aiAuditExchange())
                .with(AI_AUDIT_ROUTING_KEY);
    }

    // ==================================================================
    // 评论数变更事件（Step 2b-2）
    //   发布方：交互域（评论模块）—— 事务内写 outbox，内容域消费更新 cms_article.comment_count
    //   消费方：内容域（CommentCountConsumer）
    //   事件体：org.example.cmscontracts.event.CommentCountChangedEvent（绝对值 + 时间戳防乱序）
    // ==================================================================
    public static final String COMMENT_COUNT_EXCHANGE = "comment.count.exchange";
    public static final String COMMENT_COUNT_QUEUE = "comment.count.queue";
    public static final String COMMENT_COUNT_ROUTING_KEY = "comment.count.changed";

    /**
     * 评论数变更 exchange
     *
     * @return direct exchange
     */
    @Bean
    public DirectExchange commentCountExchange() {
        return new DirectExchange(COMMENT_COUNT_EXCHANGE);
    }

    /**
     * 评论数变更队列（由文章模块 CommentCountConsumer 消费）
     *
     * @return 持久化队列
     */
    @Bean
    public Queue commentCountQueue() {
        return QueueBuilder.durable(COMMENT_COUNT_QUEUE).build();
    }

    /**
     * 绑定：comment.count.exchange --comment.count.changed--> comment.count.queue
     *
     * @return 绑定关系
     */
    @Bean
    public Binding commentCountBinding() {
        return BindingBuilder.bind(commentCountQueue())
                .to(commentCountExchange())
                .with(COMMENT_COUNT_ROUTING_KEY);
    }

    // ==================================================================
    // 文章阅读事件（Step 2b-2）
    //   发布方：内容域（文章详情页）—— 事务性发件箱
    //   消费方：交互域（ArticleReadConsumer 写 cms_read_history，含标题/封面快照）
    //   事件体：org.example.cmscontracts.event.ArticleReadEvent
    // ==================================================================
    public static final String ARTICLE_READ_EXCHANGE = "article.read.exchange";
    public static final String ARTICLE_READ_QUEUE = "article.read.queue";
    public static final String ARTICLE_READ_ROUTING_KEY = "article.read";

    /**
     * 文章阅读 exchange
     *
     * @return direct exchange
     */
    @Bean
    public DirectExchange articleReadExchange() {
        return new DirectExchange(ARTICLE_READ_EXCHANGE);
    }

    /**
     * 文章阅读队列（由阅读历史模块 ArticleReadConsumer 消费）
     *
     * @return 持久化队列
     */
    @Bean
    public Queue articleReadQueue() {
        return QueueBuilder.durable(ARTICLE_READ_QUEUE).build();
    }

    /**
     * 绑定：article.read.exchange --article.read--> article.read.queue
     *
     * @return 绑定关系
     */
    @Bean
    public Binding articleReadBinding() {
        return BindingBuilder.bind(articleReadQueue())
                .to(articleReadExchange())
                .with(ARTICLE_READ_ROUTING_KEY);
    }

    // ==================================================================
    // 审计日志事件（Step 2b-3）
    //   发布方：内容域（文章下架）/ 交互域（评论禁用/删除）
    //   消费方：审计域（AuditLogConsumer 写 cms_audit_log，按 messageId=eventId 幂等）
    // ==================================================================
    public static final String AUDIT_LOG_EXCHANGE = "audit.log.exchange";
    public static final String AUDIT_LOG_QUEUE = "audit.log.queue";
    public static final String AUDIT_LOG_ROUTING_KEY = "audit.log";

    /**
     * 审计日志 exchange
     *
     * @return direct exchange
     */
    @Bean
    public DirectExchange auditLogExchange() {
        return new DirectExchange(AUDIT_LOG_EXCHANGE);
    }

    /**
     * 审计日志队列（由 AuditLogConsumer 消费）
     *
     * @return 持久化队列
     */
    @Bean
    public Queue auditLogQueue() {
        return QueueBuilder.durable(AUDIT_LOG_QUEUE).build();
    }

    /**
     * 绑定：audit.log.exchange --audit.log--> audit.log.queue
     *
     * @return 绑定关系
     */
    @Bean
    public Binding auditLogBinding() {
        return BindingBuilder.bind(auditLogQueue())
                .to(auditLogExchange())
                .with(AUDIT_LOG_ROUTING_KEY);
    }

    // ==================================================================
    // 关注关系变更（A1，2026-11-16）
    //   发布方：交互域（follow 模块关注/取关，事务内写 outbox）
    //   消费方：内容域（FollowChangedConsumer → cms_content.followed_author 投影表）
    //   本服务只声明 exchange（队列/绑定由消费方声明，遵循 AMQP 分工）
    // ==================================================================
    public static final String FOLLOW_CHANGED_EXCHANGE = "follow.changed.exchange";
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

    // ==================================================================
    // 文章快照（A2，2026-11-16）
    //   发布方：内容域（文章创建/更新/发布/下架/删除，事务内写 outbox）
    //   消费方：交互域（ArticleSnapshotConsumer → cms_article_snapshot 读模型）
    //   用途：评论模块 4 处读文章服务 → 改为读本快照表
    // ==================================================================
    public static final String ARTICLE_SNAPSHOT_EXCHANGE = "article.snapshot.exchange";
    public static final String ARTICLE_SNAPSHOT_QUEUE = "article.snapshot.queue";
    public static final String ARTICLE_SNAPSHOT_ROUTING_KEY = "article.snapshot";

    /**
     * 文章快照 exchange
     *
     * @return topic exchange
     */
    @Bean
    public TopicExchange articleSnapshotExchange() {
        return new TopicExchange(ARTICLE_SNAPSHOT_EXCHANGE, true, false);
    }

    /**
     * 文章快照队列（由 ArticleSnapshotConsumer 消费）
     *
     * @return 持久化队列
     */
    @Bean
    public Queue articleSnapshotQueue() {
        return QueueBuilder.durable(ARTICLE_SNAPSHOT_QUEUE).build();
    }

    /**
     * 绑定：article.snapshot.exchange --article.snapshot--> article.snapshot.queue
     *
     * @return 绑定关系
     */
    @Bean
    public Binding articleSnapshotBinding() {
        return BindingBuilder.bind(articleSnapshotQueue())
                .to(articleSnapshotExchange())
                .with(ARTICLE_SNAPSHOT_ROUTING_KEY);
    }
}


