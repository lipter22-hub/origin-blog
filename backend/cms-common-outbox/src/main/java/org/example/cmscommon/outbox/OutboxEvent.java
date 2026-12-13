package org.example.cmscommon.outbox;

/**
 * outbox 里的一条事件记录（事务性发件箱）
 *
 * <h3>为什么需要 outbox</h3>
 * <p>
 * 业务代码常见写法是"先 commit 数据库，再发 MQ"。两步之间进程崩了、MQ 抖了，
 * 事件就<b>永久丢失</b>，下游（通知/审计/读模型）永远对不上。
 * outbox 把"要发的事件"先写进和业务同一个数据库事务，再由 relay 异步投递：
 * </p>
 * <pre>
 *   业务事务 { INSERT 业务表; INSERT outbox(status=0) }  ← 原子
 *   relay 定时扫描 status=0 → 投 MQ → UPDATE status=1
 * </pre>
 *
 * <h3>投递语义：至少一次</h3>
 * <p>
 * relay 可能重复投递（投递成功但状态更新失败），所以<b>消费端必须按 {@code eventId} 幂等</b>。
 * 这也是为什么 {@code eventId} 有唯一索引。
 * </p>
 *
 * @param id          自增主键（relay 按 id 顺序处理）
 * @param eventId     事件唯一 ID（UUID，消费端幂等键）
 * @param eventType   事件类型（如 ARTICLE_PUBLISHED）
 * @param exchange    RabbitMQ exchange
 * @param routingKey  路由键
 * @param payload     事件体（JSON 字符串）
 * @param status      0=待投递 1=已投递 2=投递失败（超过重试上限，需人工处理）
 * @param retryCount  已重试次数
 * @param nextRetryAt 下次可重试时间（NULL = 立即可投）
 * @param createdAt   创建时间
 * @param publishedAt 投递成功时间
 */
public record OutboxEvent(
        long id,
        String eventId,
        String eventType,
        String exchange,
        String routingKey,
        String payload,
        int status,
        int retryCount,
        java.time.LocalDateTime nextRetryAt,
        java.time.LocalDateTime createdAt,
        java.time.LocalDateTime publishedAt) {

    /** 待投递 */
    public static final int STATUS_PENDING = 0;

    /** 已投递 */
    public static final int STATUS_PUBLISHED = 1;

    /** 投递失败（超过重试上限，需要人工介入） */
    public static final int STATUS_FAILED = 2;
}
