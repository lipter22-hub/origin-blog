package org.example.cmsadmin.common.utils;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * {@link RedisRateLimiter} 单元测试（阶段 2）
 *
 * <h3>测什么</h3>
 * <p>
 * 令牌桶算法本身在 Lua 里（要靠真实 Redis 才跑得起来），这里测的是 <b>Java 侧的契约</b>：
 * </p>
 * <ol>
 *   <li>Lua 返回 1 → 放行；返回 0 → 拒绝</li>
 *   <li>传给 Lua 的 5 个参数（容量/速率/周期毫秒/时间戳/TTL）顺序和值正确</li>
 *   <li>Redis 异常时 <b>fail-open</b>（放行），不能把业务带崩</li>
 *   <li>周期传 0 时按 1 毫秒兜底，不会除零</li>
 * </ol>
 *
 * <h3>注意：Mockito 与可变参数</h3>
 * <p>
 * {@code execute(script, keys, Object... args)} 的第三段是可变参数。
 * 用单个 {@code any()} 只能匹配"一个参数"，我们实际传了 5 个 —— 必须写 5 个匹配器，
 * 否则 stub 匹配不上、返回默认值 null，测试会莫名其妙地全部失败。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RedisRateLimiterTest {

    private static final String KEY = "ratelimit:127.0.0.1:org.example.DemoController.list";

    @Mock private StringRedisTemplate redisTemplate;

    private RedisRateLimiter limiter;

    @BeforeEach
    void setUp() {
        limiter = new RedisRateLimiter(redisTemplate);
    }

    /** 统一 stub：5 个可变参数逐个匹配 */
    private void stubScriptReturning(Long value) {
        when(redisTemplate.execute(any(RedisScript.class), anyList(),
                any(), any(), any(), any(), any())).thenReturn(value);
    }

    @Test
    @DisplayName("Lua 返回 1：放行")
    void tryAcquire_shouldAllowWhenScriptReturnsOne() {
        stubScriptReturning(1L);
        assertTrue(limiter.tryAcquire(KEY, 5, 5, 60));
    }

    @Test
    @DisplayName("Lua 返回 0：拒绝")
    void tryAcquire_shouldRejectWhenScriptReturnsZero() {
        stubScriptReturning(0L);
        assertFalse(limiter.tryAcquire(KEY, 5, 5, 60));
    }

    @Test
    @DisplayName("Lua 返回 null（key 不存在等边界）：按拒绝处理")
    void tryAcquire_shouldRejectWhenScriptReturnsNull() {
        stubScriptReturning(null);
        assertFalse(limiter.tryAcquire(KEY, 5, 5, 60));
    }

    @Test
    @DisplayName("Redis 异常：fail-open 放行，不让业务 500")
    void tryAcquire_shouldFailOpenOnRedisFailure() {
        when(redisTemplate.execute(any(RedisScript.class), anyList(),
                any(), any(), any(), any(), any()))
                .thenThrow(new RedisConnectionFailureException("redis down"));

        assertTrue(limiter.tryAcquire(KEY, 5, 5, 60));
    }

    @Test
    @DisplayName("传给 Lua 的参数：容量/速率/周期毫秒/时间戳/TTL 依次正确")
    void tryAcquire_shouldPassCorrectArgs() {
        stubScriptReturning(1L);

        limiter.tryAcquire(KEY, 10, 5, 60);

        ArgumentCaptor<String> capacity = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> rate = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> periodMs = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> nowMs = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> ttlMs = ArgumentCaptor.forClass(String.class);

        verify(redisTemplate).execute(any(RedisScript.class), eq(List.of(KEY)),
                capacity.capture(), rate.capture(), periodMs.capture(),
                nowMs.capture(), ttlMs.capture());

        assertEquals("10", capacity.getValue(), "容量");
        assertEquals("5", rate.getValue(), "每个周期补充的令牌数");
        assertEquals("60000", periodMs.getValue(), "补充周期换算成毫秒");
        long now = Long.parseLong(nowMs.getValue());
        assertTrue(Math.abs(System.currentTimeMillis() - now) < 5_000, "时间戳应接近当前时间");
        long ttl = Long.parseLong(ttlMs.getValue());
        assertTrue(ttl >= 120_000, "TTL 至少两个补充周期");
    }

    @Test
    @DisplayName("周期传 0：按 1 毫秒兜底，不会除零")
    void tryAcquire_shouldGuardAgainstZeroPeriod() {
        stubScriptReturning(1L);

        assertTrue(limiter.tryAcquire(KEY, 3, 2, 0));

        ArgumentCaptor<String> periodMs = ArgumentCaptor.forClass(String.class);
        verify(redisTemplate).execute(any(RedisScript.class), eq(List.of(KEY)),
                any(), any(), periodMs.capture(), any(), any());
        assertEquals("1", periodMs.getValue());
    }
}
