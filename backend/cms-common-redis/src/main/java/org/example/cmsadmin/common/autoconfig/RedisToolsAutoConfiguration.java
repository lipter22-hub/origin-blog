package org.example.cmsadmin.common.autoconfig;

import org.example.cmsadmin.common.utils.RedisLockHelper;
import org.example.cmsadmin.common.utils.RedisNonceStore;
import org.example.cmsadmin.common.utils.RedisRateLimiter;
import org.example.cmsadmin.common.utils.RedisTaskStore;
import org.example.cmsadmin.common.web.NonceStore;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Redis 基础设施的自动配置（共享库的标准接入方式）
 *
 * <h3>为什么需要这个类</h3>
 * <p>
 * 这三个工具类原来是 {@code @Component}，靠主站的 {@code @SpringBootApplication}
 * 扫描 {@code org.example.cmsadmin} 才能注册。
 * 一旦新服务（例如 ai-service）的启动类在别的包（{@code org.example.cmsai}），
 * 就扫不到它们 → 注入时 {@code NoSuchBeanDefinitionException}，
 * 而报错信息看起来像"依赖没加"，非常难查。
 * </p>
 * <p>
 * 标准做法是共享库自己声明"我要提供哪些 Bean"：在
 * {@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}
 * 里登记本类，Spring Boot 启动时会自动加载，**不依赖消费者的扫描路径**。
 * </p>
 *
 * <h3>为什么用 @Bean 而不是 @ComponentScan</h3>
 * <p>
 * {@code common.utils} 包里还有 {@code OssUploadUtil} 等不属于本模块的类。
 * 用 {@code @ComponentScan} 会把它们一起扫进来（虽然同包不报错，但含糊）。
 * 显式 {@code @Bean} 能把"这个库到底提供什么"写在明面上。
 * </p>
 *
 * <h3>全部带 @ConditionalOnMissingBean</h3>
 * <p>
 * 消费方想换成自己的实现（比如测试里替换、或将来换 Redisson）时，
 * 只要自己声明一个同类 Bean 就能覆盖，不用改这个库。
 * </p>
 */
@AutoConfiguration
public class RedisToolsAutoConfiguration {

    /**
     * 分布式锁（SET NX PX + Lua compare-and-delete）
     *
     * @param redisTemplate Spring 提供的 Redis 模板
     * @return 锁工具
     */
    @Bean
    @ConditionalOnMissingBean
    public RedisLockHelper redisLockHelper(StringRedisTemplate redisTemplate) {
        return new RedisLockHelper(redisTemplate);
    }

    /**
     * 令牌桶限流（Redis Hash + Lua，贪心补充）
     *
     * @param redisTemplate Spring 提供的 Redis 模板
     * @return 限流器
     */
    @Bean
    @ConditionalOnMissingBean
    public RedisRateLimiter redisRateLimiter(StringRedisTemplate redisTemplate) {
        return new RedisRateLimiter(redisTemplate);
    }

    /**
     * 异步任务状态表（一个任务 = 一个 Redis Hash + TTL）
     *
     * @param redisTemplate Spring 提供的 Redis 模板
     * @return 任务存储
     */
    @Bean
    @ConditionalOnMissingBean
    public RedisTaskStore redisTaskStore(StringRedisTemplate redisTemplate) {
        return new RedisTaskStore(redisTemplate);
    }

    /**
     * nonce 存储（内网签名防重放，多实例共享）。
     * <p>common-web 的签名过滤器通过 {@code ObjectProvider<NonceStore>} 自动取到本实现，
     * 取不到时才退回内存实现。</p>
     *
     * @param redisTemplate Spring 提供的 Redis 模板
     * @return nonce 存储
     */
    @Bean
    @ConditionalOnMissingBean
    public NonceStore redisNonceStore(StringRedisTemplate redisTemplate) {
        return new RedisNonceStore(redisTemplate);
    }
}
