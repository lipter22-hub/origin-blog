package org.example.cmsadmin.common.annotation;

import java.lang.annotation.*;

/**
 * 限流注解 — 基于 Redis 令牌桶算法（阶段 2：跨实例共享）
 * <p>
 * 标注在 Controller 方法上，AOP 切面自动拦截并按「IP + 接口」维度限流。
 * </p>
 * <p>
 * 令牌桶存在 Redis（Lua 脚本实现），多实例共享同一个桶；
 * 阶段 2 之前是每个实例各一份 Bucket4j 桶，N 个实例等于 N 倍额度。
 * </p>
 *
 * <h3>使用示例</h3>
 * <pre>{@code
 * // 登录接口：每分钟最多 5 次（防暴力破解）
 * @RateLimit(capacity = 5, refillRate = 5, refillPeriod = 60)
 *
 * // 一般接口：每秒最多 3 次（防刷）
 * @RateLimit(capacity = 3, refillRate = 3, refillPeriod = 1)
 * }</pre>
 *
 * <h3>参数说明</h3>
 * <ul>
 *   <li><b>capacity</b>：令牌桶容量（允许的最大突发请求数）</li>
 *   <li><b>refillRate</b>：每次补充的令牌数</li>
 *   <li><b>refillPeriod</b>：补充周期（秒）</li>
 * </ul>
 * <p>
 * 例如 capacity=5, refillRate=5, refillPeriod=60 表示：
 * 每分钟最多 5 个请求，桶容量 5 个令牌，每 60 秒补充 5 个令牌
 * </p>
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RateLimit {

    /**
     * 令牌桶容量（最大突发请求数）
     *
     * @return 桶容量，默认 5
     */
    long capacity() default 5;

    /**
     * 每次补充的令牌数
     *
     * @return 每次补充令牌数，默认 5
     */
    long refillRate() default 5;

    /**
     * 补充周期（秒）
     * <p>
     * 例如 60 表示每 60 秒补充 refillRate 个令牌
     * </p>
     *
     * @return 补充周期秒数，默认 60
     */
    long refillPeriod() default 60;
}