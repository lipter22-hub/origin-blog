package org.example.cmsadmin.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 熔断/降级配置（阶段 5.2）。
 *
 * <p>为什么不用 Resilience4j 的 {@code @CircuitBreaker} 注解：
 * 注解方式的阈值只能来自启动时的 {@code resilience4j.*}，无法按"业务目标"（ai / content-read）
 * 统一管理，也无法在 Nacos 接上后只改一处。这里用 {@code @ConfigurationProperties} 承载，
 * 5.1 接 Nacos 时只改配置来源，键名/语义不变；{@code enabled} 由包装类在每次调用时读取，
 * 刷新后立即生效（A/B 压测不再需要重启或改阈值 hack）。</p>
 *
 * <p>注意：CircuitBreaker 实例创建后阈值不可变，阈值改后需重启；只有 enabled 是热生效的。</p>
 */
@Data
@Component
@RefreshScope
@ConfigurationProperties(prefix = "cms.resilience")
public class CmsResilienceProperties {

    /** AI 下游（ai-service）熔断配置 */
    private Instance ai = new Instance();

    /** 内容域读接口熔断配置 */
    private Instance contentRead = new Instance();

    /**
     * 取指定目标的配置
     *
     * @param target 目标名：ai / content-read
     * @return 配置；未知目标返回 null
     */
    public Instance byTarget(String target) {
        if ("ai".equals(target)) {
            return ai;
        }
        if ("content-read".equals(target)) {
            return contentRead;
        }
        return null;
    }

    /**
     * 单个熔断目标配置
     */
    @Data
    public static class Instance {

        /** 是否启用熔断；false = 直接调用（A/B 压测用，热生效） */
        private boolean enabled = true;

        /** 滑动窗口大小 */
        private int slidingWindowSize = 10;

        /** 窗口内最少调用数（低于此值不计算失败率；默认值必须显式配小，否则测试期要失败 100 次才打开） */
        private int minimumNumberOfCalls = 5;

        /** 失败率阈值（百分比） */
        private float failureRateThreshold = 50f;

        /** 打开状态持续时间 */
        private Duration waitDurationInOpenState = Duration.ofSeconds(30);

        /** 半开状态允许的探测调用数 */
        private int permittedNumberOfCallsInHalfOpenState = 3;

        /** 是否自动从 OPEN 转 HALF_OPEN（不依赖流量触发） */
        private boolean automaticTransitionFromOpenToHalfOpenEnabled = true;
    }
}
