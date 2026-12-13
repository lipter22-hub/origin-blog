package org.example.cmsadmin.common.web;

import java.time.Duration;

/**
 * nonce 一次性存储（防重放）
 *
 * <h3>为什么需要它</h3>
 * <p>
 * 签名方案里"时间窗 60 秒"意味着：同一个签名在 60 秒内可以被<b>重复使用</b>。
 * 如果攻击者在网关上抓到一个请求（或通过日志拿到签名），可以在窗口内反复重放。
 * 用 nonce 去重后，同一个 nonce 只能用一次。
 * </p>
 *
 * <h3>为什么定义成接口</h3>
 * <p>
 * 实现有两种：
 * <ul>
 *   <li>{@code InMemoryNonceStore}（common-web）：单实例可用，多实例互相看不到 → 只能开发/测试</li>
 *   <li>{@code RedisNonceStore}（common-redis）：多实例共享，生产必须用这个</li>
 * </ul>
 * 接口放 {@code cms-common-core}（零 Spring 依赖），两条实现各自在所在模块自动装配，
 * 避免 common-web 反向依赖 redis。
 * </p>
 */
public interface NonceStore {

    /**
     * 尝试占用一个 nonce
     *
     * @param nonce 一次性随机串
     * @param ttl   占用有效期（应 ≥ 签名时间窗）
     * @return true = 首次使用（放行）；false = 已经用过（疑似重放，拒绝）
     */
    boolean tryUse(String nonce, Duration ttl);
}
