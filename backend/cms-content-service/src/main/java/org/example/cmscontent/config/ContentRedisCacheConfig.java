package org.example.cmscontent.config;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.boot.autoconfigure.cache.RedisCacheManagerBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;

/**
 * Redis 缓存配置（Step 3：随内容域从主站迁移）
 *
 * <h3>为什么不能自己 new CacheManager</h3>
 * <p>
 * 自定义 CacheManager 会让 Spring Boot 的
 * {@code spring.cache.redis.*}（key-prefix / enable-statistics / time-to-live）静默失效。
 * 正确做法是用 Boot 的两个官方扩展点：{@link RedisCacheConfiguration} +
 * {@link RedisCacheManagerBuilderCustomizer}（CLAUDE 规则 26）。
 * </p>
 *
 * <h3>缓存 key 隔离</h3>
 * <p>
 * 主站与内容域共用同一个 Redis 实例，靠 yml 的
 * {@code spring.cache.redis.key-prefix=content:} 隔离（标准约定 §12.3）。
 * 缓存名（articleDetail/hotArticles/...）保持一致，便于将来直接对照。
 * </p>
 */
@Configuration
public class ContentRedisCacheConfig {

    /** 默认 TTL：10 分钟（各缓存区域在 customizer 里覆盖） */
    private static final Duration DEFAULT_TTL = Duration.ofMinutes(10);

    /**
     * 缓存默认配置（JSON 序列化 + 默认 TTL）
     *
     * <h3>为什么用 JSON 而不是 JDK 序列化</h3>
     * <p>
     * 业务 VO 没有实现 {@code Serializable}，JDK 序列化会直接抛
     * {@code NotSerializableException}；而且改成 JSON 后 Redis 里人能看懂，调试方便。
     * 打开 {@code activateDefaultTyping} 是为了让 {@code List<VO>} 反序列化后仍是原类型
     * （否则会变成 {@code List<LinkedHashMap>}）。
     * </p>
     *
     * @return 缓存配置
     */
    @Bean
    public RedisCacheConfiguration redisCacheConfiguration() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        // 安全：只允许"项目自身 + JDK 集合/时间/基础类型"参与多态反序列化。
        // 原 LaissezFaireSubTypeValidator = 放行一切（共享 Redis 中可被写入 @class → 任意类实例化），
        // 改为白名单后，缓存 JSON 里出现其它类名会直接反序列化失败（fail-closed）。
        BasicPolymorphicTypeValidator typeValidator = BasicPolymorphicTypeValidator.builder()
                .allowIfSubType("org.example.")
                .allowIfSubType("java.util.")
                .allowIfSubType("java.time.")
                .allowIfSubType("java.math.")
                .allowIfSubType("java.lang.")
                .build();
        objectMapper.activateDefaultTyping(
                typeValidator,
                ObjectMapper.DefaultTyping.NON_FINAL,
                JsonTypeInfo.As.PROPERTY
        );

        return RedisCacheConfiguration.defaultCacheConfig()
                // 关键：本类提供了 RedisCacheConfiguration bean，Boot 会跳过自动配置，
                // 于是 yml 里的 spring.cache.redis.key-prefix 不再生效（与主站共用 Redis 时
                // 缓存 key 会撞车：articleDetail/hotArticles 等）。这里显式加前缀隔离。
                .prefixCacheNameWith("content:")
                .entryTtl(DEFAULT_TTL)
                .serializeKeysWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new GenericJackson2JsonRedisSerializer(objectMapper)));
    }

    /**
     * 按领域设置各自 TTL
     *
     * <p>读多写少的分级策略：分类/作者榜 60min、热门文章/标签 30min、文章详情 10min。</p>
     *
     * @param base 默认缓存配置
     * @return 只负责覆盖各区域 TTL 的 customizer
     */
    @Bean
    public RedisCacheManagerBuilderCustomizer redisCacheTtlCustomizer(RedisCacheConfiguration base) {
        return builder -> builder
                .withCacheConfiguration("categoryList", base.entryTtl(Duration.ofMinutes(60)))
                .withCacheConfiguration("topAuthors", base.entryTtl(Duration.ofMinutes(60)))
                .withCacheConfiguration("hotArticles", base.entryTtl(Duration.ofMinutes(30)))
                .withCacheConfiguration("hotTags", base.entryTtl(Duration.ofMinutes(30)))
                .withCacheConfiguration("articleDetail", base.entryTtl(Duration.ofMinutes(10)));
    }
}
