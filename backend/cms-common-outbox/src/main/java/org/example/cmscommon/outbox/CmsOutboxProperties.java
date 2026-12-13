package org.example.cmscommon.outbox;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * outbox 配置（前缀 {@code cms.outbox}）
 *
 * <h3>各服务独立配置，互不影响</h3>
 * <p>
 * 每个服务读写的是<b>自己 schema</b> 里的 {@code outbox} 表，relay 频率/批次可按服务调整。
 * 默认值适合一般业务服务，不需要在每个服务的 yml 里重复写。
 * </p>
 *
 * <h3>⚠️ 与 RabbitMQ publisher confirm 的关系</h3>
 * <p>
 * outbox 要正确判断"是否真的投递成功"，必须配合：
 * </p>
 * <pre>
 *   spring.rabbitmq.publisher-confirm-type: correlated
 *   spring.rabbitmq.publisher-returns: true
 *   spring.rabbitmq.template.mandatory: true
 * </pre>
 * <p>
 * 启动时有守卫会检查，缺了会直接启动失败（而不是静默丢事件）。
 * </p>
 */
@ConfigurationProperties(prefix = "cms.outbox")
public class CmsOutboxProperties {

    /** 是否启用 outbox（relay 与小工具都受控于此） */
    private boolean enabled = true;

    /** relay 扫描间隔（毫秒），默认 2 秒 */
    private long fixedDelayMs = 2000;

    /** 单批最多处理多少条，避免一次循环过大 */
    private int batchSize = 100;

    /** 最大重试次数，超过后置为 status=2（投递失败，需人工处理） */
    private int maxRetry = 5;

    /** 重试退避基数（秒）：第 n 次失败后等 n 倍 */
    private int retryBackoffSeconds = 10;

    /** 分布式锁 TTL（秒）：必须明显大于单批最长耗时 */
    private int lockTtlSeconds = 30;

    /** 等待 broker confirm 的超时（秒） */
    private long confirmTimeoutSeconds = 5;

    /** outbox 表名（默认 outbox；同一 schema 内唯一即可） */
    private String tableName = "outbox";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public long getFixedDelayMs() {
        return fixedDelayMs;
    }

    public void setFixedDelayMs(long fixedDelayMs) {
        this.fixedDelayMs = fixedDelayMs;
    }

    public int getBatchSize() {
        return batchSize;
    }

    public void setBatchSize(int batchSize) {
        this.batchSize = batchSize;
    }

    public int getMaxRetry() {
        return maxRetry;
    }

    public void setMaxRetry(int maxRetry) {
        this.maxRetry = maxRetry;
    }

    public int getRetryBackoffSeconds() {
        return retryBackoffSeconds;
    }

    public void setRetryBackoffSeconds(int retryBackoffSeconds) {
        this.retryBackoffSeconds = retryBackoffSeconds;
    }

    public int getLockTtlSeconds() {
        return lockTtlSeconds;
    }

    public void setLockTtlSeconds(int lockTtlSeconds) {
        this.lockTtlSeconds = lockTtlSeconds;
    }

    public long getConfirmTimeoutSeconds() {
        return confirmTimeoutSeconds;
    }

    public void setConfirmTimeoutSeconds(long confirmTimeoutSeconds) {
        this.confirmTimeoutSeconds = confirmTimeoutSeconds;
    }

    public String getTableName() {
        return tableName;
    }

    public void setTableName(String tableName) {
        this.tableName = tableName;
    }
}
