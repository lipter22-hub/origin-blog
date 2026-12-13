package org.example.cmscontent.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 内容域 MQ 常量契约守卫（3D-4 新增）
 *
 * <h3>为什么需要这个测试</h3>
 * <p>
 * 内容域与主站通过 RabbitMQ 交互，exchange / routing key 是**跨服务契约**：
 * 一旦有人改了 {@link ContentMqConstants} 里的值而主站 RabbitMQConfig 没同步，
 * 消息会发到不存在的 exchange（被 broker 静默丢弃，不报错），表现为"通知/审计不生效"，
 * 排查成本极高。这个测试把"主站契约值"固化为字面量断言，改值会立刻红。
 * </p>
 *
 * <p>
 * 为什么不直接反射比对主站 RabbitMQConfig：content-service 的测试 classpath 没有
 * cms-admin 模块（不能反向依赖），所以只能用字面量断言 + 注释标注来源。
 * 将来 4.3/4.4 拆 interaction/user 时，每个服务都按这个模式加自己的契约守卫。
 * </p>
 */
class ContentMqConstantsTest {

    /**
     * 发布方 exchange / routing key 必须与主站 cms-admin RabbitMQConfig 逐字一致
     * （来源：backend/cms-admin/src/main/java/org/example/cmsadmin/common/config/RabbitMQConfig.java）
     */
    @Test
    @DisplayName("发布方 exchange/routing：与主站契约一致")
    void publishConstantsShouldMatchMonolithContract() {
        // 点赞通知（主站 LikeConsumer 消费）
        assertEquals("like.exchange", ContentMqConstants.LIKE_EXCHANGE);
        assertEquals("like", ContentMqConstants.LIKE_ROUTING_KEY);

        // 审计通知（主站 AuditConsumer 消费）
        assertEquals("audit.exchange", ContentMqConstants.AUDIT_EXCHANGE);
        assertEquals("audit", ContentMqConstants.AUDIT_ROUTING_KEY);

        // 阅读事件（主站 ReadHistoryConsumer 消费）
        assertEquals("article.read.exchange", ContentMqConstants.ARTICLE_READ_EXCHANGE);
        assertEquals("article.read", ContentMqConstants.ARTICLE_READ_ROUTING_KEY);

        // 文章快照（主站 ArticleSnapshotConsumer 消费）
        assertEquals("article.snapshot.exchange", ContentMqConstants.ARTICLE_SNAPSHOT_EXCHANGE);
        assertEquals("article.snapshot", ContentMqConstants.ARTICLE_SNAPSHOT_ROUTING_KEY);

        // 审计日志（主站 AuditLogConsumer 消费，outbox 链路）
        assertEquals("audit.log.exchange", ContentMqConstants.AUDIT_LOG_EXCHANGE);
        assertEquals("audit.log", ContentMqConstants.AUDIT_LOG_ROUTING_KEY);
    }

    /**
     * 3G 启用消费者时用到的 exchange/queue/routing，同样必须与主站一致
     */
    @Test
    @DisplayName("消费方 exchange/queue/routing：与主站契约一致")
    void consumerConstantsShouldMatchMonolithContract() {
        assertEquals("user.profile.exchange", ContentMqConstants.USER_PROFILE_EXCHANGE);
        assertEquals("user.profile.changed", ContentMqConstants.USER_PROFILE_ROUTING_KEY);
        assertEquals("user.profile.queue", ContentMqConstants.USER_PROFILE_QUEUE);

        assertEquals("comment.count.exchange", ContentMqConstants.COMMENT_COUNT_EXCHANGE);
        assertEquals("comment.count.changed", ContentMqConstants.COMMENT_COUNT_ROUTING_KEY);
        assertEquals("comment.count.queue", ContentMqConstants.COMMENT_COUNT_QUEUE);
    }
}
