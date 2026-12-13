package org.example.cmscommon.outbox;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * outbox 自动装配（阶段 4.2 Step 2b-0）
 *
 * <h3>引入即生效</h3>
 * <p>
 * 任何服务只要：① 有 JdbcTemplate（数据源）② 有 RabbitTemplate ③ 有 RedisLockHelper
 * （通常引入 {@code cms-common-redis}），就会自动得到 outbox 能力，
 * 不需要在业务代码里 {@code @Import} 或用 {@code @ComponentScan} 扫这个包。
 * </p>
 *
 * <h3>使用三件套</h3>
 * <ol>
 *   <li>在自己 schema 里建 {@code outbox} 表（DDL 见 docs/微服务标准约定.md §6）</li>
 *   <li>在业务事务里调 {@link OutboxWriter#append 写事件}</li>
 *   <li>应用开启 {@code @EnableScheduling}（relay 靠 {@code @Scheduled} 触发）</li>
 * </ol>
 *
 * <h3>配置（可全部用默认值）</h3>
 * <pre>
 *   cms.outbox.enabled: true
 *   cms.outbox.fixed-delay-ms: 2000
 *   cms.outbox.batch-size: 100
 *   cms.outbox.max-retry: 5
 *   cms.outbox.retry-backoff-seconds: 10
 *   cms.outbox.lock-ttl-seconds: 30
 *   cms.outbox.confirm-timeout-seconds: 5
 *   cms.outbox.table-name: outbox
 * </pre>
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "cms.outbox", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(CmsOutboxProperties.class)
public class CmsOutboxAutoConfiguration {

    /**
     * 发布守卫：启动即校验 publisher confirm / returns / mandatory，缺失则启动失败
     *
     * @param connectionFactory Spring AMQP 连接工厂
     * @param rabbitTemplate    应用里的 RabbitTemplate（自定义 bean 也适用）
     * @return 守卫
     */
    @Bean
    @ConditionalOnMissingBean
    public OutboxPublisherGuard outboxPublisherGuard(ConnectionFactory connectionFactory,
                                                     RabbitTemplate rabbitTemplate) {
        return new OutboxPublisherGuard(connectionFactory, rabbitTemplate);
    }

    /**
     * outbox 写入器：业务事务内追加待投递事件
     *
     * @param jdbcTemplate 数据源模板
     * @param properties   outbox 配置
     * @return 写入器
     */
    @Bean
    @ConditionalOnMissingBean
    public OutboxWriter outboxWriter(JdbcTemplate jdbcTemplate, CmsOutboxProperties properties) {
        return new OutboxWriter(jdbcTemplate, properties.getTableName());
    }

    /**
     * outbox 投递器：定时把待投递事件发到 MQ
     *
     * <p>锁 key 按应用名区分，多服务共用一个 Redis 时互不干扰。</p>
     *
     * @param jdbcTemplate  数据源模板
     * @param rabbitTemplate Rabbit 模板
     * @param lockHelper    分布式锁
     * @param properties    outbox 配置
     * @param environment   环境（取 spring.application.name 组装锁 key）
     * @return 投递器
     */
    @Bean
    @ConditionalOnMissingBean
    public OutboxRelay outboxRelay(JdbcTemplate jdbcTemplate,
                                   RabbitTemplate rabbitTemplate,
                                   org.example.cmsadmin.common.utils.RedisLockHelper lockHelper,
                                   CmsOutboxProperties properties,
                                   Environment environment,
                                   ObjectProvider<MeterRegistry> meterRegistryProvider) {
        String appName = environment.getProperty("spring.application.name", "unknown");
        return new OutboxRelay(jdbcTemplate, rabbitTemplate, lockHelper, properties, appName,
                meterRegistryProvider.getIfAvailable());
    }
}
