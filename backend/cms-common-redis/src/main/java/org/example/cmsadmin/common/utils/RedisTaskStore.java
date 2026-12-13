package org.example.cmsadmin.common.utils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 基于 Redis 的"异步任务状态"存储（阶段 2）
 *
 * <h3>为什么需要它</h3>
 * <p>
 * 形态是「POST 返回 taskId，前端拿 taskId 轮询进度」的异步任务。原来进度快照存在
 * 控制器的 {@code ConcurrentHashMap<String, Map<String,Object>>} 里 ——
 * 又是**进程内状态**：
 * </p>
 * <pre>
 * 实例A 受理了重建任务 → taskId 存在 A 的内存里
 * 前端轮询 → 负载均衡打到实例B → B 的内存里没有这个 taskId
 *          → "任务不存在或已过期"（明明任务正在跑）
 * </pre>
 *
 * <h3>结构：一个任务 = 一个 Redis Hash</h3>
 * <pre>
 * key   es:reindex:task:b6970c75c2b24b66     ← 命名空间 + taskId
 * field taskId   = b6970c75c2b24b66
 *       status   = RUNNING / SUCCESS / FAILED
 *       total    = 24
 *       indexed  = 24
 *       costMs   = 443
 * </pre>
 * <p>
 * 整个 Hash 带 TTL（默认 1 小时），过期后查询即"任务不存在或已过期"——
 * 与原来的语义一致，但**跨进程可见**。
 * </p>
 *
 * <h3>为什么 value 统一存字符串</h3>
 * <p>
 * Redis 的 Hash 只有字符串语义（Lettuce 的序列化器上我们用的是 String）。
 * 存 {@code "24"} 而不是 {@code 24}，读出来由调用方按自己的 schema 转回数字 ——
 * 这样这个工具类可以给任何任务用，不需要知道字段类型。
 * </p>
 *
 * <h3>故障策略：fail-open</h3>
 * <p>
 * Redis 不可用时：
 * </p>
 * <ul>
 *   <li>{@link #create} / {@link #update} → 只告警，不抛异常（任务照常执行，只是查不到进度）</li>
 *   <li>{@link #get} → 返回 null（调用方会报"任务不存在"）</li>
 * </ul>
 * <p>
 * 进度查询失败不该让"已经跑起来的重建任务"中断。
 * </p>
 */
@Slf4j
@RequiredArgsConstructor
public class RedisTaskStore {

    private final StringRedisTemplate redisTemplate;

    /**
     * 创建一个任务快照
     *
     * @param namespace 命名空间（例如 {@code es:reindex:task}）
     * @param taskId    任务 ID
     * @param fields    初始字段（value 为 null 的字段会被忽略）
     * @param ttl       存活时间，到期后查询就是"不存在"
     */
    public void create(String namespace, String taskId, Map<String, Object> fields, Duration ttl) {
        String key = key(namespace, taskId);
        try {
            Map<String, String> data = toStringMap(fields);
            if (!data.isEmpty()) {
                redisTemplate.opsForHash().putAll(key, data);
            }
            redisTemplate.expire(key, ttl);
        } catch (Exception e) {
            log.warn("任务快照写入失败（不影响任务本身执行）: key={}, cause={}", key, e.getMessage());
        }
    }

    /**
     * 合并更新字段（会顺手续期 TTL，避免"更新时 key 已过期"导致半个任务）
     *
     * @param namespace 命名空间
     * @param taskId    任务 ID
     * @param fields    要更新的字段
     * @param ttl       续期用的存活时间
     */
    public void update(String namespace, String taskId, Map<String, Object> fields, Duration ttl) {
        String key = key(namespace, taskId);
        try {
            Map<String, String> data = toStringMap(fields);
            if (!data.isEmpty()) {
                redisTemplate.opsForHash().putAll(key, data);
            }
            redisTemplate.expire(key, ttl);
        } catch (Exception e) {
            log.warn("任务快照更新失败: key={}, cause={}", key, e.getMessage());
        }
    }

    /**
     * 读取任务快照
     *
     * @param namespace 命名空间
     * @param taskId    任务 ID
     * @return 字段表；任务不存在或已过期返回 null
     */
    public Map<String, String> get(String namespace, String taskId) {
        String key = key(namespace, taskId);
        try {
            Map<Object, Object> raw = redisTemplate.opsForHash().entries(key);
            if (raw == null || raw.isEmpty()) {
                return null;
            }
            Map<String, String> result = new LinkedHashMap<>();
            raw.forEach((k, v) -> result.put(String.valueOf(k), v == null ? null : String.valueOf(v)));
            return result;
        } catch (Exception e) {
            log.warn("任务快照读取失败: key={}, cause={}", key, e.getMessage());
            return null;
        }
    }

    /**
     * 删除任务快照（一般不需要，TTL 会自己清）
     *
     * @param namespace 命名空间
     * @param taskId    任务 ID
     */
    public void delete(String namespace, String taskId) {
        try {
            redisTemplate.delete(key(namespace, taskId));
        } catch (Exception e) {
            log.warn("任务快照删除失败: namespace={}, taskId={}", namespace, taskId);
        }
    }

    /**
     * 拼 Redis key
     *
     * @param namespace 命名空间
     * @param taskId    任务 ID
     * @return {@code namespace:taskId}
     */
    private String key(String namespace, String taskId) {
        return namespace + ":" + taskId;
    }

    /**
     * 把任意类型的字段值转成字符串（null 直接跳过）
     *
     * @param fields 原始字段
     * @return 字符串字段
     */
    private Map<String, String> toStringMap(Map<String, Object> fields) {
        return fields.entrySet().stream()
                .filter(e -> e.getValue() != null)
                .collect(Collectors.toMap(Map.Entry::getKey,
                        e -> String.valueOf(e.getValue()),
                        (a, b) -> b,
                        LinkedHashMap::new));
    }
}
