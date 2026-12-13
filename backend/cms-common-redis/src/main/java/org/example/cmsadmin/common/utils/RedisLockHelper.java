package org.example.cmsadmin.common.utils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * 基于 Redis 的简易分布式锁（阶段 2）
 *
 * <h3>为什么需要它</h3>
 * <p>
 * 应用要部署多个实例，但有两类东西是"全局只能有一个在跑"的：
 * </p>
 * <ul>
 *   <li>定时任务（{@code @Scheduled} 在每个实例上都会触发）</li>
 *   <li>全量重建搜索索引（重活，两个实例同时跑会重复写十万条文档）</li>
 * </ul>
 * <p>
 * 原来的做法要么没有保护，要么用 {@code AtomicBoolean} —— 后者只在<b>单个 JVM 内</b>有效。
 * </p>
 *
 * <h3>它做两件事，也只做两件事</h3>
 * <ol>
 *   <li>{@link #tryLock(String, Duration)}：{@code SET key token NX PX ttl}，抢不到立刻返回 null</li>
 *   <li>{@link #unlock(String, String)}：Lua 脚本 compare-and-delete，只删自己那把锁</li>
 * </ol>
 *
 * <h3>它<b>不</b>做什么（用之前必须知道）</h3>
 * <ul>
 *   <li><b>不续期</b>：任务跑超过 TTL，锁会自动过期，另一个实例就能进来。
 *       所以 <b>TTL 必须明显大于任务最长耗时</b>（建议 5~10 倍）</li>
 *   <li><b>不等待重试</b>：抢不到就返回 null，由调用方决定是"跳过"还是"报错"</li>
 *   <li><b>不保证公平</b>：谁先 SETNX 成功谁拿锁</li>
 *   <li><b>不做锁统计</b>：需要观测锁等待/超时的话，就该换 ShedLock 或 Redisson 了</li>
 * </ul>
 *
 * <h3>为什么释放要用 Lua</h3>
 * <p>
 * 天真的写法是 {@code if (setIfAbsent) { try { 干活 } finally { redis.delete(key) } }}，
 * 但任务超过 TTL 时会发生这种连锁反应：
 * </p>
 * <pre>
 * T=0   实例A 抢到锁（TTL 30s）
 * T=30  锁过期（A 不知道自己已失去锁）
 * T=31  实例B 抢到锁，开始跑
 * T=35  实例A 跑完 → delete(key) ← 把 B 的锁删了！
 * T=36  实例C 抢到锁 → B 和 C 同时在跑
 * </pre>
 * <p>
 * 所以必须"先比较 token 再删除"，而且比较和删除要原子 —— 这就是 Lua 脚本的用途。
 * </p>
 */
@Slf4j
@RequiredArgsConstructor
public class RedisLockHelper {

    /**
     * 释放锁的 Lua 脚本：只有 value 还等于自己的 token 时才删
     *
     * <p>KEYS[1] = 锁的 key，ARGV[1] = 加锁时写入的 token。
     * 返回 1 表示删掉了（锁确实是我的），0 表示锁已过期或被别人持有。</p>
     */
    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);

    private final StringRedisTemplate redisTemplate;

    /**
     * 尝试加锁（不阻塞）
     *
     * @param key 锁的 key，建议用 {@code lock:模块:用途} 的形式，例如 {@code lock:task:publish-scheduled}
     * @param ttl 锁的存活时间，<b>必须明显大于任务最长耗时</b>
     * @return 抢到返回本次的 token（释放时要用），抢不到返回 null
     */
    public String tryLock(String key, Duration ttl) {
        String token = UUID.randomUUID().toString();
        try {
            Boolean ok = redisTemplate.opsForValue().setIfAbsent(key, token, ttl);
            return Boolean.TRUE.equals(ok) ? token : null;
        } catch (Exception e) {
            // Redis 挂了不能把业务带崩：调用方会把 null 当作"没抢到"
            log.warn("加锁失败（Redis 异常），按未抢到处理: key={}, cause={}", key, e.getMessage());
            return null;
        }
    }

    /**
     * 释放锁（只删自己那把）
     *
     * @param key   锁的 key
     * @param token {@link #tryLock} 返回的 token
     * @return true 表示确实删掉了自己持有的锁；false 表示锁已过期或已被别人持有
     */
    public boolean unlock(String key, String token) {
        if (key == null || token == null) {
            return false;
        }
        try {
            Long deleted = redisTemplate.execute(UNLOCK_SCRIPT, List.of(key), token);
            boolean ok = deleted != null && deleted > 0;
            if (!ok) {
                // 不是错误，但要留痕：说明这次任务跑超了 TTL
                log.warn("释放锁时发现锁已不属于自己（任务可能超过 TTL）: key={}", key);
            }
            return ok;
        } catch (Exception e) {
            log.warn("释放锁失败（Redis 异常），等 TTL 自动过期: key={}, cause={}", key, e.getMessage());
            return false;
        }
    }

    /**
     * 抢到锁才执行；没抢到返回 false（不抛异常）
     *
     * <p>适合"多实例里只跑一次就够了"的场景，比如定时任务。</p>
     *
     * @param key    锁的 key
     * @param ttl    锁的存活时间
     * @param action 拿到锁后要做的事
     * @return true 表示本次执行了 action
     */
    public boolean runWithLock(String key, Duration ttl, Runnable action) {
        String token = tryLock(key, ttl);
        if (token == null) {
            return false;
        }
        try {
            action.run();
            return true;
        } finally {
            unlock(key, token);
        }
    }
}
