package org.example.cmsadmin.common.utils;

import org.example.cmsadmin.common.web.NonceStore;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;

/**
 * nonce 的 Redis 实现（多实例共享，生产必须用这个）
 *
 * <h3>为什么用 SETNX</h3>
 * <p>
 * {@code SET key value NX PX ttl} 是原子操作：多个服务实例同时收到同一个 nonce，
 * 只有一个能设置成功，其余拿到 false → 判定为重放。
 * 用 {@code get} + {@code set} 两步会有竞态窗口。
 * </p>
 *
 * <h3>key 设计</h3>
 * <pre>
 *   internal:nonce:{nonce}   TTL = 签名窗口 + 余量（默认 120s）
 * </pre>
 * <p>加前缀是为了和业务 key 隔离（Redis 是共享的）。</p>
 */
public class RedisNonceStore implements NonceStore {

    private static final String KEY_PREFIX = "internal:nonce:";

    private final StringRedisTemplate redisTemplate;

    /**
     * @param redisTemplate Spring 提供的 Redis 模板
     */
    public RedisNonceStore(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public boolean tryUse(String nonce, Duration ttl) {
        Boolean firstUse = redisTemplate.opsForValue()
                .setIfAbsent(KEY_PREFIX + nonce, "1", ttl);
        return Boolean.TRUE.equals(firstUse);
    }
}
