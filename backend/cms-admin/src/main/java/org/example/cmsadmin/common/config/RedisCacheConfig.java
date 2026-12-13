package org.example.cmsadmin.common.config;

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
 * Redis 缓存配置（Spring Cache + Redis）。
 *
 * <h3>为什么【不】在这里自己 new 一个 CacheManager</h3>
 * 早期版本的做法是 {@code @Bean CacheManager cacheManager(factory)}，用
 * {@code RedisCacheManager.builder(factory).build()} 自己造。这能工作，但代价很大：
 * Spring Boot 的 {@code RedisCacheConfiguration} 自动配置类上标着
 * {@code @ConditionalOnMissingBean}（**类级**，不是方法级），
 * 所以一旦容器里有 CacheManager 类型的 bean，整个自动配置直接退避，
 * 于是 {@code spring.cache.redis.*} 全部**静默失效**：
 * <ul>
 *   <li>{@code enable-statistics} —— 踩过：{@code cache_gets_total} 恒为 0，缓存命中率面板是死的</li>
 *   <li>{@code key-prefix} —— 拆微服务后多个服务共用一个 Redis 时，靠它隔离缓存 key</li>
 *   <li>{@code cache-null-values}、{@code time-to-live} —— 同理失效</li>
 * </ul>
 * 更隐蔽的是：以后 Boot 升级新增的缓存能力，这个项目也【自动拿不到，而且不会有任何提示】。
 *
 * <h3>现在的做法：用 Boot 自动配置 + 它的两个官方扩展点</h3>
 * 反编译 {@code spring-boot-autoconfigure-3.5.16} 的 {@code RedisCacheConfiguration}
 * 可以看到自动配置的方法签名里带了两个 ObjectProvider：
 * <pre>
 * RedisCacheManager cacheManager(
 *     CacheProperties, CacheManagerCustomizers,
 *     ObjectProvider&lt;RedisCacheConfiguration&gt;,                  // ← 扩展点①
 *     ObjectProvider&lt;RedisCacheManagerBuilderCustomizer&gt;,       // ← 扩展点②
 *     RedisConnectionFactory, ResourceLoader)
 * </pre>
 * <ul>
 *   <li>① {@code determineConfiguration()} 里是
 *       {@code configuration.getIfAvailable(() -> createConfiguration(...))}：
 *       只要容器里有一个 {@link RedisCacheConfiguration} bean，Boot 就用你的。
 *       → 本类的 {@link #redisCacheConfiguration()} 负责序列化和默认 TTL。</li>
 *   <li>② {@code builderCustomizers.orderedStream().forEach(...)}，在 {@code build()} 之前执行。
 *       → 本类的 {@link #redisCacheTtlCustomizer(RedisCacheConfiguration)} 负责每个缓存区域各自的 TTL。</li>
 * </ul>
 * 而 {@code enable-statistics} 是在 {@code cacheManager()} 内部直接对 builder 调的，
 * 与上面两个扩展点无关 —— 所以现在只要配置
 * {@code spring.cache.redis.enable-statistics: true}（见 application-dev.yml）就会生效。
 *
 * <h3>注意：提供 RedisCacheConfiguration bean 的副作用</h3>
 * 一旦提供了这个 bean，Boot 的 {@code createConfiguration()} 就被跳过，方法里的
 * {@code spring.cache.redis.time-to-live / cache-null-values / key-prefix / use-key-prefix}
 * **不再生效**，这几项必须写在 {@link #redisCacheConfiguration()} 里。
 * 只有 {@code enable-statistics} 是例外（它作用在 builder 上，与配置对象无关）。
 *
 * <h3>缓存策略（按读多写少程度分级）</h3>
 * <ul>
 *   <li><b>categoryList</b>：分类列表 60 分钟 —— 变动频率极低</li>
 *   <li><b>topAuthors</b>：作者榜 60 分钟 —— 按已发布文章数排序，变动慢</li>
 *   <li><b>hotArticles</b>：热门文章 30 分钟 —— 阅读量会变，但能容忍延迟</li>
 *   <li><b>hotTags</b>：热门标签 30 分钟</li>
 *   <li><b>articleDetail</b>：文章详情 10 分钟 —— 有增删改时靠 {@code @CacheEvict} 主动失效</li>
 * </ul>
 *
 * <h3>缓存的边界（与并发控制的关系，重要）</h3>
 * 放进缓存的必须是「展示型、读多写少、不参与并发竞争判断」的数据。
 * 将来实体如果加了 {@code @Version}（乐观锁）或需要 {@code SELECT ... FOR UPDATE}（悲观锁），
 * 那些参与并发判断的读**必须走数据库，不能走缓存**，否则读到的可能是旧版本号，
 * 会导致乐观锁反复失败或脏写。
 */
@Configuration
public class RedisCacheConfig {

    /** 默认 TTL：10 分钟（各缓存区域在 customizer 里覆盖） */
    private static final Duration DEFAULT_TTL = Duration.ofMinutes(10);

    /**
     * 扩展点①：缓存默认配置（序列化方式 + 默认 TTL）。
     * <p>
     * Boot 的 {@code determineConfiguration()} 会优先使用这个 bean，
     * 而不是它自己按 {@code spring.cache.redis.*} 拼出来的那份。
     * </p>
     *
     * <h4>为什么必须自定义序列化，不能用 Boot 默认的</h4>
     * <p>
     * Boot 默认值是 {@code JdkSerializationRedisSerializer}（反编译可见
     * {@code new JdkSerializationRedisSerializer(classLoader)}），要求被缓存的对象
     * {@code implements Serializable}。而本项目的 {@code PublicArticleVO}、
     * {@code CategoryVO}、{@code TopAuthorVO}、{@code Tag} **都没有实现 Serializable**，
     * 用 JDK 序列化会直接抛 {@code NotSerializableException}；
     * 而且业务 VO 加 {@code Serializable} 还会带来版本兼容问题（改字段就反序列化失败）。
     * 所以这里用 JSON 序列化。
     * </p>
     *
     * <h4>为什么 ObjectMapper 要这么配</h4>
     * <ul>
     *   <li>{@code JavaTimeModule}：VO 里有 {@code LocalDateTime}，Jackson 默认不认 java.time</li>
     *   <li>{@code WRITE_DATES_AS_TIMESTAMPS} 关掉：日期写成 ISO 字符串，Redis 里人能看懂</li>
     *   <li>{@code activateDefaultTyping}：JSON 里写入 {@code @class}，
     *       反序列化时才能还原成原始类型；不加的话 {@code List<VO>} 取出来会变成
     *       {@code List<LinkedHashMap>}（泛型擦除），后续强转直接 ClassCastException</li>
     * </ul>
     *
     * @return 缓存默认配置
     */
    @Bean
    public RedisCacheConfiguration redisCacheConfiguration() {
        // 自定义 ObjectMapper：注册 JavaTimeModule 以支持 LocalDateTime 等 Java 8 时间类型
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS); // 日期写为 ISO 字符串而非时间戳
        // 启用默认类型信息：JSON 中写入 @class 字段，反序列化时能正确还原为原始类型（解决泛型擦除导致的 LinkedHashMap 问题）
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
                .entryTtl(DEFAULT_TTL)
                // key 用 String 序列化：Redis CLI / Navicat 里直接可读，调试方便
                .serializeKeysWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer()))
                // value 用 JSON 序列化：不要求 Serializable，且跨版本兼容
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new GenericJackson2JsonRedisSerializer(objectMapper)));
    }

    /**
     * 扩展点②：给每个缓存区域单独设置 TTL。
     * <p>
     * Boot 自动配置创建 CacheManager 时，会在 {@code build()} 之前依次执行容器里
     * 所有 {@link RedisCacheManagerBuilderCustomizer}，所以这里只负责「差异化」的部分，
     * 默认值仍由 {@link #redisCacheConfiguration()} 提供。
     * </p>
     * <p>
     * 这里出现过的缓存名也会被顺带创建出来（{@code withCacheConfiguration} 的副作用），
     * 所以不需要再用 {@code withInitialCacheConfigurations} 预建。
     * </p>
     *
     * @param base 默认缓存配置（由 {@link #redisCacheConfiguration()} 提供）
     * @return 只负责覆盖各区域 TTL 的 customizer
     */
    @Bean
    public RedisCacheManagerBuilderCustomizer redisCacheTtlCustomizer(RedisCacheConfiguration base) {
        return builder -> builder
                .withCacheConfiguration("categoryList", base.entryTtl(Duration.ofMinutes(60)))  // 分类列表 1 小时
                .withCacheConfiguration("topAuthors", base.entryTtl(Duration.ofMinutes(60)))    // 作者榜 1 小时
                .withCacheConfiguration("hotArticles", base.entryTtl(Duration.ofMinutes(30)))   // 热门文章 30 分钟
                .withCacheConfiguration("hotTags", base.entryTtl(Duration.ofMinutes(30)))       // 热门标签 30 分钟
                .withCacheConfiguration("articleDetail", base.entryTtl(Duration.ofMinutes(10))); // 文章详情 10 分钟
    }
}
