package org.example.cmsadmin.common.utils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.util.List;

/**
 * 基于 Redis 的分布式令牌桶限流器（阶段 2）
 *
 * <h3>为什么不用本地的 Bucket4j 了</h3>
 * <p>
 * 原来的 {@code RateLimitAspect} 把令牌桶放在
 * {@code ConcurrentHashMap<String, Bucket>} 里 —— <b>每个实例各存一份</b>。
 * 2 个实例 = 2 倍额度，5 个实例 = 5 倍额度，限流形同虚设。
 * </p>
 * <p>实测证据（改造前）：实例B 被 {@code @RateLimit(capacity=1)} 拒绝后，
 * 实例A 用同一个 IP 调同一个接口仍然放行。</p>
 *
 * <h3>为什么不用 Bucket4j 的 Redis 后端</h3>
 * <p>
 * Bucket4j 8.x 的 Redis 支持要额外引
 * {@code bucket4j_jdk17-redis-common} + {@code bucket4j_jdk17-lettuce}
 * 两个 artifact，还要装配 {@code RedisProxyManager}。
 * 而令牌桶的语义只有十几行，用一段 Lua 就够，且与 {@link RedisLockHelper}
 * 保持同一套"手写 Redis 原语"的风格。
 * </p>
 *
 * <h3>算法：贪心补充（greedy refill）</h3>
 * <p>
 * 与原来 {@code Refill.greedy(rate, period)} 的语义一致 ——
 * 令牌是<b>连续</b>补充的，不是"每 period 秒一次性补满"：
 * </p>
 * <pre>
 * tokens = min(capacity, tokens + elapsedMs * refillRate / periodMs)
 * </pre>
 * <p>
 * 存两个字段在 Redis Hash 里：{@code tokens}（当前令牌数，小数）和
 * {@code ts}（上次补充时间戳，毫秒）。整个"读→算→写"放在 Lua 里原子执行。
 * </p>
 *
 * <h3>故障策略：fail-open（Redis 挂了就放行）</h3>
 * <p>
 * 限流是"保护性"设施，不是业务功能。Redis 不可用时不放行会让整个站点 500。
 * 所以这里选择<b>放行并告警</b>，把风险留给上游（网关/WAF）。
 * 注意这与 {@link RedisLockHelper} 的选择相反（那里是 fail-safe 不执行），
 * 因为两者失败的后果不同：锁失效会导致重复写，限流失效只是短时额度过量。
 * </p>
 */
@Slf4j
@RequiredArgsConstructor
public class RedisRateLimiter {

    /**
     * 令牌桶 Lua 脚本
     *
     * <p>KEYS[1] = 桶的 key；ARGV = capacity, refillRate, periodMs, nowMs, ttlMs。
     * 返回 1 表示放行（已扣 1 个令牌），0 表示拒绝。</p>
     */
    private static final DefaultRedisScript<Long> TOKEN_BUCKET_SCRIPT = new DefaultRedisScript<>(
            "local key = KEYS[1]\n"
            + "local capacity = tonumber(ARGV[1])\n"
            + "local refillRate = tonumber(ARGV[2])\n"
            + "local periodMs = tonumber(ARGV[3])\n"
            + "local now = tonumber(ARGV[4])\n"
            + "local ttlMs = tonumber(ARGV[5])\n"
            + "local d = redis.call('hmget', key, 'tokens', 'ts')\n"
            + "local tokens = tonumber(d[1])\n"
            + "local ts = tonumber(d[2])\n"
            + "if tokens == nil or ts == nil then\n"
            + "  tokens = capacity\n"
            + "  ts = now\n"
            + "else\n"
            + "  local elapsed = now - ts\n"
            + "  if elapsed > 0 then\n"
            + "    tokens = math.min(capacity, tokens + (elapsed * refillRate) / periodMs)\n"
            + "    ts = now\n"
            + "  end\n"
            + "end\n"
            + "local allowed = 0\n"
            + "if tokens >= 1 then\n"
            + "  tokens = tokens - 1\n"
            + "  allowed = 1\n"
            + "end\n"
            + "redis.call('hset', key, 'tokens', tokens, 'ts', ts)\n"
            + "redis.call('pexpire', key, ttlMs)\n"
            + "return allowed",
            Long.class);

    private final StringRedisTemplate redisTemplate;

    /**
     * 尝试获取 1 个令牌（不阻塞）
     *
     * @param key               桶的 key，建议 {@code ratelimit:<ip>:<方法>}
     * @param capacity          桶容量（最大突发请求数）
     * @param refillRate        每个补充周期补充的令牌数
     * @param refillPeriodSec   补充周期（秒）
     * @return true 放行；false 拒绝
     */
    public boolean tryAcquire(String key, long capacity, long refillRate, long refillPeriodSec) {
        long periodMs = Math.max(1L, refillPeriodSec * 1000L);
        // 空闲桶自动过期：至少 1 分钟，或两个补充周期，避免 key 无限堆积
        long ttlMs = Math.max(periodMs * 2L, 60_000L);
        try {
            Long allowed = redisTemplate.execute(TOKEN_BUCKET_SCRIPT, List.of(key),
                    String.valueOf(capacity),
                    String.valueOf(refillRate),
                    String.valueOf(periodMs),
                    String.valueOf(System.currentTimeMillis()),
                    String.valueOf(ttlMs));
            return allowed != null && allowed > 0L;
        } catch (Exception e) {
            // fail-open：限流器故障不应让业务 500
            log.warn("Redis 限流失败，本次放行（fail-open）: key={}, cause={}", key, e.getMessage());
            return true;
        }
    }
}
