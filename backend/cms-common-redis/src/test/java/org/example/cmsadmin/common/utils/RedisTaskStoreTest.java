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
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * {@link RedisTaskStore} 单元测试（阶段 2）
 *
 * <h3>测什么</h3>
 * <ol>
 *   <li>key 的拼法：{@code namespace:taskId}（拼错就查不到）</li>
 *   <li>写进去的值都是字符串（数字 24 → "24"），null 字段被跳过</li>
 *   <li>{@code create} 要设 TTL；{@code update} 也要续期（否则更新时可能 key 已过期）</li>
 *   <li>读：Hash 为空 → 返回 null（调用方据此报"任务不存在"）</li>
 *   <li>Redis 异常时不抛（fail-open），读返回 null、写只告警</li>
 * </ol>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RedisTaskStoreTest {

    private static final String NS = "es:reindex:task";
    private static final String ID = "b6970c75c2b24b66";
    private static final String KEY = NS + ":" + ID;
    private static final Duration TTL = Duration.ofHours(1);

    @Mock private StringRedisTemplate redisTemplate;
    @Mock private HashOperations<String, Object, Object> hashOps;

    private RedisTaskStore store;

    @BeforeEach
    void setUp() {
        store = new RedisTaskStore(redisTemplate);
        when(redisTemplate.opsForHash()).thenReturn(hashOps);
    }

    // ==================== 创建 ====================

    @Test
    @DisplayName("create：key 是 namespace:taskId，字段值全部转成字符串，并设置 TTL")
    void create_shouldWriteStringFieldsAndSetTtl() {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("taskId", ID);
        fields.put("status", "RUNNING");
        fields.put("total", 24L);
        fields.put("indexed", 0);

        store.create(NS, ID, fields, TTL);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, String>> captor = ArgumentCaptor.forClass(Map.class);
        verify(hashOps).putAll(eq(KEY), captor.capture());
        Map<String, String> written = captor.getValue();

        assertEquals("RUNNING", written.get("status"));
        assertEquals("24", written.get("total"), "数字要存成字符串");
        assertEquals("0", written.get("indexed"));
        verify(redisTemplate).expire(eq(KEY), eq(TTL));
    }

    @Test
    @DisplayName("create：value 为 null 的字段被跳过（Map.of 不允许 null，这里防一手）")
    void create_shouldSkipNullFields() {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("taskId", ID);
        fields.put("error", null);

        store.create(NS, ID, fields, TTL);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, String>> captor = ArgumentCaptor.forClass(Map.class);
        verify(hashOps).putAll(eq(KEY), captor.capture());
        assertFalse(captor.getValue().containsKey("error"));
    }

    @Test
    @DisplayName("create：Redis 异常只告警，不抛（任务本身要继续跑）")
    void create_shouldNotThrowOnRedisFailure() {
        doThrow(new RedisConnectionFailureException("down"))
                .when(hashOps).putAll(anyString(), anyMap());

        assertDoesNotThrow(() -> store.create(NS, ID, Map.of("taskId", ID), TTL));
    }

    // ==================== 更新 ====================

    @Test
    @DisplayName("update：合并字段并续期 TTL（避免更新时 key 已过期）")
    void update_shouldMergeAndRefreshTtl() {
        store.update(NS, ID, Map.of("status", "SUCCESS", "indexed", 24), TTL);

        verify(hashOps).putAll(eq(KEY), anyMap());
        verify(redisTemplate).expire(eq(KEY), eq(TTL));
    }

    @Test
    @DisplayName("update：Redis 异常只告警，不抛")
    void update_shouldNotThrowOnRedisFailure() {
        doThrow(new RedisConnectionFailureException("down"))
                .when(hashOps).putAll(anyString(), anyMap());

        assertDoesNotThrow(() -> store.update(NS, ID, Map.of("status", "FAILED"), TTL));
    }

    // ==================== 读取 ====================

    @Test
    @DisplayName("get：把 Object 键值转成 String 键值")
    void get_shouldReturnStringMap() {
        Map<Object, Object> raw = new LinkedHashMap<>();
        raw.put("taskId", ID);
        raw.put("status", "SUCCESS");
        raw.put("total", "24");
        when(hashOps.entries(KEY)).thenReturn(raw);

        Map<String, String> result = store.get(NS, ID);

        assertNotNull(result);
        assertEquals("SUCCESS", result.get("status"));
        assertEquals("24", result.get("total"));
    }

    @Test
    @DisplayName("get：Hash 为空（任务不存在或已过期）→ 返回 null")
    void get_shouldReturnNullWhenMissing() {
        when(hashOps.entries(KEY)).thenReturn(Map.of());

        assertNull(store.get(NS, ID));
    }

    @Test
    @DisplayName("get：Redis 异常 → 返回 null（调用方报'任务不存在'），不抛")
    void get_shouldReturnNullOnRedisFailure() {
        when(hashOps.entries(KEY)).thenThrow(new RedisConnectionFailureException("down"));

        assertNull(store.get(NS, ID));
    }
}
