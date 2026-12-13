package org.example.cmsadmin.common.config;

/**
 * 单个限流接口的 override 值（阶段 5.1：Nacos 热更新）。
 *
 * <p>字段为包装类型，方便只覆盖其中一项；为 {@code null} 时沿用
 * {@link org.example.cmsadmin.common.annotation.RateLimit} 注解上的默认值。</p>
 *
 * <p>用 record 保证不可变：Nacos 刷新时 Spring 会整体替换 map 中的 value，
 * 不会出现旧对象被并发改写、读到半初始化字段的问题。</p>
 *
 * @param capacity     令牌桶容量
 * @param refillRate   每个补充周期补充的令牌数
 * @param refillPeriod 补充周期（秒）
 */
public record RateLimitOverride(Long capacity, Long refillRate, Long refillPeriod) {
}
