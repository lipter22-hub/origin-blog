package org.example.cmscontent.config;

/**
 * 内容域 MQ 常量（Step 3D-1）
 *
 * <h3>为什么内容域要自己维护一份常量</h3>
 * <p>
 * 主站的 {@code RabbitMQConfig} 在 cms-admin 模块里，内容域不能依赖它（会打破服务边界）。
 * 这里只放"内容域会用到"的 exchange / routing key / queue 名，**取值必须与主站
 * RabbitMQConfig 完全一致**（否则消息发到不同 exchange 或声明参数不一致导致
 * PRECONDITION_FAILED 406）。
 * </p>
 *
 * <h3>amqp 声明分工（与标准约定一致）</h3>
 * <ul>
 *   <li><b>发布方</b>声明 exchange（{@link ContentRabbitConfig} 里声明）</li>
 *   <li><b>消费方</b>声明自己的 queue + binding</li>
 * </ul>
 *
 * <h3>3D 期间的边界（重要）</h3>
 * <p>
 * 本类里的 QUEUE 常量（USER_PROFILE_QUEUE / COMMENT_COUNT_QUEUE）是给 3G 启用消费者时用的；
 * 3D 期间内容域**不声明、不监听**这些队列，避免与主站消费者竞争消费（同队列名 = 消息被
 * 随机分给两个进程，两个库各更新一半）。
 * </p>
 */
public final class ContentMqConstants {

    private ContentMqConstants() {
        // 常量类
    }

    // ==================== 内容域发布：点赞 / 取消点赞通知 ====================

    /** 点赞通知 exchange（主站 RabbitMQConfig 同名同参数：Direct） */
    public static final String LIKE_EXCHANGE = "like.exchange";

    /** 点赞通知 routing key */
    public static final String LIKE_ROUTING_KEY = "like";

    // ==================== 内容域发布：审计通知（文章下架） ====================

    /** 审计通知 exchange（Direct） */
    public static final String AUDIT_EXCHANGE = "audit.exchange";

    /** 审计通知 routing key */
    public static final String AUDIT_ROUTING_KEY = "audit";

    // ==================== 内容域发布：阅读事件 ====================

    /** 阅读事件 exchange（Direct） */
    public static final String ARTICLE_READ_EXCHANGE = "article.read.exchange";

    /** 阅读事件 routing key */
    public static final String ARTICLE_READ_ROUTING_KEY = "article.read";

    // ==================== 内容域发布：文章快照事件 ====================

    /** 文章快照 exchange（Topic；与主站声明参数一致） */
    public static final String ARTICLE_SNAPSHOT_EXCHANGE = "article.snapshot.exchange";

    /** 文章快照 routing key */
    public static final String ARTICLE_SNAPSHOT_ROUTING_KEY = "article.snapshot";

    // ==================== 内容域发布：审计日志事件（outbox） ====================

    /** 审计日志 exchange（Direct；消费者在审计域/主站） */
    public static final String AUDIT_LOG_EXCHANGE = "audit.log.exchange";

    /** 审计日志 routing key */
    public static final String AUDIT_LOG_ROUTING_KEY = "audit.log";

    // ==================== 内容域消费（3G 启用，3D 不声明不使用） ====================

    /** 用户资料变更 exchange（Direct；主站/未来 user-service 发布） */
    public static final String USER_PROFILE_EXCHANGE = "user.profile.exchange";

    /** 用户资料变更 routing key */
    public static final String USER_PROFILE_ROUTING_KEY = "user.profile.changed";

    /** 用户资料变更队列（3G 内容域消费者专用） */
    public static final String USER_PROFILE_QUEUE = "user.profile.queue";

    /** 评论数变更 exchange（Direct；交互域发布） */
    public static final String COMMENT_COUNT_EXCHANGE = "comment.count.exchange";

    /** 评论数变更 routing key */
    public static final String COMMENT_COUNT_ROUTING_KEY = "comment.count.changed";

    /** 评论数变更队列（3G 内容域消费者专用） */
    public static final String COMMENT_COUNT_QUEUE = "comment.count.queue";
}
