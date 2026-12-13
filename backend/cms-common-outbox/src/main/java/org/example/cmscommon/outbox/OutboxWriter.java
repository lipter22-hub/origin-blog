package org.example.cmscommon.outbox;

import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * outbox 写入器：业务事务内"顺手"记一条待投递事件
 *
 * <h3>使用方式（重要）</h3>
 * <pre>
 *   &#64;Transactional
 *   public void publishArticle(...) {
 *       articleMapper.insert(article);                 // 业务写
 *       outboxWriter.append("ARTICLE_PUBLISHED",       // 同一事务内写事件
 *               "cms.content.exchange", "article.published", json);
 *   }
 * </pre>
 * <p>
 * 因为本方法加入调用方事务（{@link Propagation#MANDATORY}），业务回滚时事件一起回滚；
 * 业务提交时事件一定在库 —— 这就是"事务性"发件箱的关键。
 * </p>
 *
 * <h3>为什么强制要求已有事务</h3>
 * <p>
 * 如果调用方没有事务，append 会自己提交（autocommit），就退化成"先写事件后写业务"，
 * 一旦业务失败会发出不存在的事件。用 {@code MANDATORY} 让这种误用在开发期直接报错。
 * </p>
 */
@Slf4j
public class OutboxWriter {

    private static final Pattern TABLE_NAME_PATTERN = Pattern.compile("[A-Za-z0-9_]+");

    private final JdbcTemplate jdbcTemplate;
    private final String insertSql;

    /**
     * @param jdbcTemplate 当前服务的数据源模板
     * @param tableName    outbox 表名（只允许字母/数字/下划线，防止 SQL 拼接注入）
     */
    public OutboxWriter(JdbcTemplate jdbcTemplate, String tableName) {
        if (tableName == null || !TABLE_NAME_PATTERN.matcher(tableName).matches()) {
            throw new IllegalStateException("cms.outbox.table-name 非法（只允许字母/数字/下划线）: " + tableName);
        }
        this.jdbcTemplate = jdbcTemplate;
        this.insertSql = """
                INSERT INTO %s (event_id, event_type, exchange_name, routing_key, payload, status,
                                retry_count, created_at)
                VALUES (?, ?, ?, ?, ?, 0, 0, NOW())
                """.formatted(tableName);
    }

    /**
     * 在当前事务内追加一条待投递事件
     *
     * @param eventType  事件类型（消费端按它分发）
     * @param exchange   RabbitMQ exchange
     * @param routingKey 路由键
     * @param payload    事件体（JSON）
     * @return 事件唯一 ID（消费端幂等键）
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public String append(String eventType, String exchange, String routingKey, String payload) {
        String eventId = UUID.randomUUID().toString();
        jdbcTemplate.update(insertSql, eventId, eventType, exchange, routingKey, payload);
        log.debug("outbox 已记录事件: type={}, eventId={}", eventType, eventId);
        return eventId;
    }
}
