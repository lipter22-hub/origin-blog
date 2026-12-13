package org.example.cmscommon.outbox;

import lombok.extern.slf4j.Slf4j;
import io.micrometer.core.instrument.MeterRegistry;
import org.example.cmsadmin.common.utils.RedisLockHelper;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * outbox 投递器（relay）：把库里待投递的事件发到 MQ
 *
 * <h3>为什么需要分布式锁</h3>
 * <p>
 * {@code @Scheduled} 在每个实例都会触发。多实例下不加锁 = 同一事件被投递 N 次
 * （消费端虽然幂等，但白白浪费）。用 Redis 锁保证同一时刻只有一个实例在跑。
 * 锁 key 带应用名（{@code lock:outbox-relay:cms-admin}），
 * 主站与 content-service 共用一个 Redis 时互不干扰。
 * </p>
 *
 * <h3>⚠️ 为什么必须等 publisher confirm（实测踩过的坑）</h3>
 * <p>
 * 第一版只调 {@code rabbitTemplate.convertAndSend(...)}，然后直接标记"已投递"。
 * 实测：exchange 不存在时 <b>convertAndSend 不抛异常</b>（broker 在 channel 上异步报错），
 * outbox 里状态已是 1、published_at 已写 —— 但消息根本没到 MQ。
 * 这正是 outbox 要防的"事件丢失"，只在"发件箱"这一层做是不够的。
 * </p>
 * <p>
 * 修法：用 {@link CorrelationData} 等 broker 的 ack/nack，并检查
 * {@link CorrelationData#getReturned()}（配合 publisher-returns + mandatory，
 * 覆盖"exchange 在但没有队列绑定"的情况）：
 * </p>
 * <pre>
 *   ack 且未 returned → 真的投递成功，才更新 outbox
 *   nack / 超时 / returned → 抛异常 → 走重试
 * </pre>
 * <p>
 * 前置配置由 {@link OutboxPublisherGuard} 在启动时强校验（缺了直接启动失败）。
 * </p>
 *
 * <h3>重试策略</h3>
 * <ul>
 *   <li>失败：{@code retry_count++}，按 {@code retry_backoff_seconds * retry_count} 推迟下次</li>
 *   <li>超过 {@code max-retry}：置为 status=2（人工处理），避免毒消息堵住队列</li>
 * </ul>
 *
 * <h3>使用前提</h3>
 * <p>应用需要开启 {@code @EnableScheduling}（定时触发 relay）。</p>
 */
@Slf4j
public class OutboxRelay {

    private static final Pattern TABLE_NAME_PATTERN = Pattern.compile("[A-Za-z0-9_]+");

    private final JdbcTemplate jdbcTemplate;
    private final RabbitTemplate rabbitTemplate;
    private final RedisLockHelper lockHelper;
    private final CmsOutboxProperties properties;
    /** 指标（可选：使用方有 micrometer/actuator 时上报；null 则跳过） */
    private final MeterRegistry meterRegistry;
    /** 应用名（指标 tag，区分服务） */
    private final String applicationName;
    private final String lockKey;
    private final String selectSql;
    private final String markPublishedSql;
    private final String markRetrySql;

    /**
     * @param jdbcTemplate  当前服务的数据源模板
     * @param rabbitTemplate Rabbit 模板（须已开 publisher confirm/returns，由守卫校验）
     * @param lockHelper    分布式锁
     * @param properties    outbox 配置
     * @param applicationName 应用名（用于区分锁 key，避免多服务互抢）
     */
    public OutboxRelay(JdbcTemplate jdbcTemplate,
                       RabbitTemplate rabbitTemplate,
                       RedisLockHelper lockHelper,
                       CmsOutboxProperties properties,
                       String applicationName,
                       MeterRegistry meterRegistry) {
        String tableName = properties.getTableName();
        if (tableName == null || !TABLE_NAME_PATTERN.matcher(tableName).matches()) {
            throw new IllegalStateException("cms.outbox.table-name 非法（只允许字母/数字/下划线）: " + tableName);
        }
        this.jdbcTemplate = jdbcTemplate;
        this.rabbitTemplate = rabbitTemplate;
        this.lockHelper = lockHelper;
        this.properties = properties;
        this.meterRegistry = meterRegistry;
        this.applicationName = applicationName == null || applicationName.isBlank()
                ? "unknown" : applicationName;
        this.lockKey = "lock:outbox-relay:" + this.applicationName;

        this.selectSql = """
                SELECT id, event_id, event_type, exchange_name, routing_key, payload, status,
                       retry_count, next_retry_at, created_at, published_at
                FROM %s
                WHERE status = 0 AND (next_retry_at IS NULL OR next_retry_at <= NOW())
                ORDER BY id
                LIMIT ?
                """.formatted(tableName);
        this.markPublishedSql = "UPDATE " + tableName
                + " SET status = 1, published_at = NOW() WHERE id = ?";
        /*
         * 失败重试：注意<b>赋值顺序</b>。
         *
         * MySQL 的 UPDATE 赋值是<b>从左到右</b>求值的：后面的表达式会读到前面已被更新的列值。
         * 实测踩过：把 retry_count = retry_count + 1 放第一个时，
         * 后面 (retry_count + 1) * backoff 用到的是"更新后的值 + 1"，退避时间翻倍（10s 变 20s），
         * 且 status 的阈值判断提前一次触发。
         *
         * 所以必须把 retry_count 放到<b>最后</b>，让前两个表达式读到的都是本次更新前的旧值。
         */
        this.markRetrySql = """
                UPDATE %s
                SET status = CASE WHEN retry_count + 1 >= ? THEN 2 ELSE 0 END,
                    next_retry_at = DATE_ADD(NOW(), INTERVAL (retry_count + 1) * ? SECOND),
                    retry_count = retry_count + 1
                WHERE id = ?
                """.formatted(tableName);
    }

    /**
     * 定时投递（fixedDelay 从配置读，默认 2 秒）
     */
    @Scheduled(fixedDelayString = "${cms.outbox.fixed-delay-ms:2000}")
    public void relay() {
        boolean acquired = lockHelper.runWithLock(lockKey,
                Duration.ofSeconds(properties.getLockTtlSeconds()), this::relayBatch);
        if (!acquired) {
            log.trace("outbox relay 本轮被其它实例持有锁，跳过: key={}", lockKey);
        }
    }

    /**
     * 处理一批待投递事件（包内可见，便于测试）
     */
    void relayBatch() {
        // 查一批待投递事件
        List<OutboxEvent> pending = jdbcTemplate.query(selectSql,
                (rs, rowNum) -> new OutboxEvent(
                        rs.getLong("id"),
                        rs.getString("event_id"),
                        rs.getString("event_type"),
                        rs.getString("exchange_name"),
                        rs.getString("routing_key"),
                        rs.getString("payload"),
                        rs.getInt("status"),
                        rs.getInt("retry_count"),
                        rs.getTimestamp("next_retry_at") == null ? null : rs.getTimestamp("next_retry_at").toLocalDateTime(),
                        rs.getTimestamp("created_at") == null ? null : rs.getTimestamp("created_at").toLocalDateTime(),
                        rs.getTimestamp("published_at") == null ? null : rs.getTimestamp("published_at").toLocalDateTime()),
                properties.getBatchSize());

        if (pending.isEmpty()) {
            return;
        }
        log.info("outbox relay 待投递 {} 条: lockKey={}", pending.size(), lockKey);
        for (OutboxEvent event : pending) {
            try {
                publishWithConfirm(event);
                jdbcTemplate.update(markPublishedSql, event.id());
                increment("cms.outbox.published", event);
                log.debug("outbox 投递成功: id={}, type={}", event.id(), event.eventType());
            } catch (Exception e) {
                jdbcTemplate.update(markRetrySql,
                        properties.getMaxRetry(), properties.getRetryBackoffSeconds(), event.id());
                increment("cms.outbox.failed", event);
                if (event.retryCount() + 1 >= properties.getMaxRetry()) {
                    increment("cms.outbox.failed.terminal", event);
                }
                log.warn("outbox 投递失败（将重试）: id={}, type={}, err={}",
                        event.id(), event.eventType(), e.getMessage());
            }
        }
    }

    /**
     * 递增投递指标（没有 micrometer 时静默跳过；指标失败不能影响投递）
     *
     * @param metric 指标名
     * @param event  事件（用作 type tag）
     */
    private void increment(String metric, OutboxEvent event) {
        if (meterRegistry == null) {
            return;
        }
        try {
            meterRegistry.counter(metric, "application", applicationName, "type", event.eventType())
                    .increment();
        } catch (Exception ignored) {
            // 指标异常不影响业务
        }
    }

    /**
     * 发送并等待 broker 确认（ack/nack + 是否被退回）
     *
     * <h3>⚠️ 为什么用 {@link RabbitTemplate#send} 而不是 {@code convertAndSend}</h3>
     * <p>
     * outbox 里的 payload 已经是<b>JSON 字符串</b>。{@code convertAndSend} 会把它交给
     * 当前服务的 {@code MessageConverter} 再序列化一次：
     * </p>
     * <pre>
     *   主站（Jackson2JsonMessageConverter）：JSON 字符串 → 再加一层引号转义
     *       线上实际内容："{\"source\":\"cms-admin\"}"   ← 消费端解析出的是字符串不是对象
     *   content-service（默认 SimpleMessageConverter）：JSON 字符串 → 原样字节
     *       线上实际内容：{"source":"content-service"}
     * </pre>
     * <p>
     * 同一个共享 relay 在两个服务上产生<b>两种线上格式</b>（实测踩到）。
     * 所以这里直接构造 {@link Message}：UTF-8 原始字节 + content-type=application/json，
     * 与各服务的 converter 配置无关，保证全公司一套格式。
     * </p>
     *
     * @param event 待投递事件
     * @throws Exception nack / 超时 / 无路由（returned）
     */
    private void publishWithConfirm(OutboxEvent event) throws Exception {
        CorrelationData correlation = new CorrelationData(event.eventId());

        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setContentEncoding(StandardCharsets.UTF_8.name());
        props.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        // 把 outbox eventId 透传为 AMQP messageId：消费端可用它做幂等
        // （审计日志等"插入型"消费者需要去重键，否则重投会写重复行）
        props.setMessageId(event.eventId());
        Message message = new Message(event.payload().getBytes(StandardCharsets.UTF_8), props);

        rabbitTemplate.send(event.exchange(), event.routingKey(), message, correlation);

        CorrelationData.Confirm confirm = correlation.getFuture()
                .get(properties.getConfirmTimeoutSeconds(), TimeUnit.SECONDS);
        if (confirm == null || !confirm.isAck()) {
            throw new AmqpException("broker 未确认（nack）: "
                    + (confirm == null ? "no confirm" : confirm.getReason()));
        }
        if (correlation.getReturned() != null) {
            throw new AmqpException("消息无路由（exchange 存在但没有匹配队列）: "
                    + event.routingKey());
        }
    }
}
