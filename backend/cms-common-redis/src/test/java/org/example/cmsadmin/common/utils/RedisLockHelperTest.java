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
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * {@link RedisLockHelper} 单元测试（阶段 2）
 *
 * <h3>测什么</h3>
 * <p>
 * 这个工具类只有两个动作（抢锁 / 释放），但每个都容易写错，所以按"错法"来测：
 * </p>
 * <ol>
 *   <li>抢到锁时，<b>写入的值</b>必须和返回的 token 一致（否则释放时永远删不掉）</li>
 *   <li>抢不到锁时返回 null，不能抛异常</li>
 *   <li>Redis 异常时返回 null（锁服务挂了不能带崩业务）</li>
 *   <li>释放锁要"只删自己那把"—— 靠 Lua 返回值判断</li>
 *   <li>{@code runWithLock} 抢不到时<b>不能执行</b>业务代码</li>
 * </ol>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RedisLockHelperTest {

    private static final String KEY = "lock:task:publish-scheduled";
    private static final Duration TTL = Duration.ofMinutes(5);

    @Mock private StringRedisTemplate redisTemplate;
    @Mock private ValueOperations<String, String> valueOps;

    private RedisLockHelper helper;

    @BeforeEach
    void setUp() {
        helper = new RedisLockHelper(redisTemplate);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
    }

    // ==================== 加锁 ====================

    @Test
    @DisplayName("抢到锁：返回 token，且写入 Redis 的值就是这个 token")
    void tryLock_shouldWriteSameTokenAsReturned() {
        when(valueOps.setIfAbsent(eq(KEY), anyString(), eq(TTL))).thenReturn(true);

        String token = helper.tryLock(KEY, TTL);

        assertNotNull(token);
        ArgumentCaptor<String> written = ArgumentCaptor.forClass(String.class);
        verify(valueOps).setIfAbsent(eq(KEY), written.capture(), eq(TTL));
        // 关键断言：写入的值 == 返回的 token，否则 unlock 时永远匹配不上
        assertEquals(token, written.getValue());
    }

    @Test
    @DisplayName("抢不到锁：返回 null，不抛异常")
    void tryLock_shouldReturnNullWhenHeld() {
        when(valueOps.setIfAbsent(eq(KEY), anyString(), eq(TTL))).thenReturn(false);

        assertNull(helper.tryLock(KEY, TTL));
    }

    @Test
    @DisplayName("Redis 异常：按没抢到处理，不让业务崩")
    void tryLock_shouldReturnNullOnRedisFailure() {
        when(valueOps.setIfAbsent(eq(KEY), anyString(), eq(TTL)))
                .thenThrow(new RedisConnectionFailureException("redis down"));

        assertNull(helper.tryLock(KEY, TTL));
    }

    // ==================== 释放 ====================

    @Test
    @DisplayName("释放自己持有的锁：Lua 返回 1 → true")
    void unlock_shouldReturnTrueWhenOwned() {
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any()))
                .thenReturn(1L);

        assertTrue(helper.unlock(KEY, "token-a"));
        verify(redisTemplate).execute(any(RedisScript.class), eq(List.of(KEY)), eq("token-a"));
    }

    @Test
    @DisplayName("锁已过期或被别人持有：Lua 返回 0 → false（不误删）")
    void unlock_shouldReturnFalseWhenNotOwned() {
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any()))
                .thenReturn(0L);

        assertFalse(helper.unlock(KEY, "token-a"));
    }

    @Test
    @DisplayName("token 为 null：直接返回 false，不去碰 Redis")
    void unlock_shouldSkipWhenTokenNull() {
        assertFalse(helper.unlock(KEY, null));
        verifyNoInteractions(redisTemplate);
    }

    @Test
    @DisplayName("释放时 Redis 异常：返回 false（等 TTL 自动过期）")
    void unlock_shouldReturnFalseOnRedisFailure() {
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any()))
                .thenThrow(new RedisConnectionFailureException("redis down"));

        assertFalse(helper.unlock(KEY, "token-a"));
    }

    // ==================== 抢到才执行 ====================

    @Test
    @DisplayName("runWithLock：抢到 → 执行、并释放锁")
    void runWithLock_shouldRunAndRelease() {
        when(valueOps.setIfAbsent(eq(KEY), anyString(), eq(TTL))).thenReturn(true);
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any())).thenReturn(1L);

        AtomicInteger runs = new AtomicInteger();
        boolean executed = helper.runWithLock(KEY, TTL, runs::incrementAndGet);

        assertTrue(executed);
        assertEquals(1, runs.get());
        verify(redisTemplate).execute(any(RedisScript.class), anyList(), any());
    }

    @Test
    @DisplayName("runWithLock：没抢到 → 业务代码一次都不执行")
    void runWithLock_shouldNotRunWhenLocked() {
        when(valueOps.setIfAbsent(eq(KEY), anyString(), eq(TTL))).thenReturn(false);

        AtomicInteger runs = new AtomicInteger();
        boolean executed = helper.runWithLock(KEY, TTL, runs::incrementAndGet);

        assertFalse(executed);
        assertEquals(0, runs.get());
    }

    @Test
    @DisplayName("runWithLock：业务抛异常也要释放锁")
    void runWithLock_shouldReleaseEvenIfActionThrows() {
        when(valueOps.setIfAbsent(eq(KEY), anyString(), eq(TTL))).thenReturn(true);
        when(redisTemplate.execute(any(RedisScript.class), anyList(), any())).thenReturn(1L);

        assertThrows(IllegalStateException.class,
                () -> helper.runWithLock(KEY, TTL, () -> { throw new IllegalStateException("boom"); }));

        verify(redisTemplate).execute(any(RedisScript.class), anyList(), any());
    }
}
