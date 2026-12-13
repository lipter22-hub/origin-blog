package org.example.cmscommon.web.security;

import org.example.cmsadmin.common.web.NonceStore;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * nonce 内存存储（默认实现，仅适合单实例）
 *
 * <h3>什么时候用</h3>
 * <p>
 * 服务没有引入 {@code cms-common-redis}（或没有 StringRedisTemplate）时的兜底实现。
 * 单实例开发/测试完全够用。
 * </p>
 *
 * <h3>为什么多实例不行</h3>
 * <p>
 * 网关把请求轮询到实例 A 和 B：同一个 nonce 在 A 用过、B 不知道 → 重放能通过 B。
 * 所以生产环境必须用 {@code RedisNonceStore}（common-redis 自动装配，优先级高于本实现）。
 * </p>
 *
 * <h3>清理策略</h3>
 * <p>
 * 每次写入时按"每 1024 次"做一次过期清理，避免无界增长；不使用后台线程（服务不该为它开线程）。
 * </p>
 */
public class InMemoryNonceStore implements NonceStore {

    /** 每写入多少次做一次过期清理 */
    private static final int CLEANUP_INTERVAL = 1024;

    private final Map<String, Long> expiryMillis = new ConcurrentHashMap<>();
    private volatile int writes = 0;

    @Override
    public boolean tryUse(String nonce, Duration ttl) {
        long now = System.currentTimeMillis();
        long expireAt = now + ttl.toMillis();
        // compute 保证"检查 + 写入"是原子的：
        //   · key 不存在 → 占用成功
        //   · 已存在且已过期 → 用新过期时间覆盖并视为首次使用
        //   · 已存在且未过期 → 拒绝（重放）
        boolean[] firstUse = {false};
        expiryMillis.compute(nonce, (key, previousExpireAt) -> {
            if (previousExpireAt == null || previousExpireAt < now) {
                firstUse[0] = true;
                return expireAt;
            }
            firstUse[0] = false;
            return previousExpireAt;
        });
        if (++writes % CLEANUP_INTERVAL == 0) {
            cleanup(now);
        }
        return firstUse[0];
    }

    private void cleanup(long now) {
        expiryMillis.entrySet().removeIf(entry -> entry.getValue() < now);
    }
}
