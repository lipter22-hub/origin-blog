package org.example.cmsadmin.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 阶段 5.1：限流阈值热更新配置（从 Nacos 的 {@code cms-admin.yml} 读取）。
 *
 * <p>key 约定为 {@code ClassSimpleName-methodName}，例如：</p>
 * <pre>{@code
 * cms:
 *   rate-limit:
 *     overrides:
 *       "PublicArticleController-list":
 *         capacity: 2
 *         refill-rate: 1
 *         refill-period: 60
 * }</pre>
 *
 * <p>注意：key 用 ClassSimpleName 而不是全限定名，避免 map key 里的点被
 * Spring Binder 当成嵌套属性；分隔符用 {@code -} 而不是 {@code #}，因为
 * Nacos 配置会被解析成扁平 property name，Binder 会把 {@code #} 当作非法
 * 字符丢掉（实测 key 变成 {@code PublicArticleControllerlist}，导致查不到
 * override）。如果以后出现同名 Controller/重载方法，再引入参数签名。</p>
 *
 * <p>该类由 {@code @ConfigurationProperties} 绑定。admin 实际运行中观察到
 * Nacos 刷新后 {@code RateLimitProperties} 的 map 仍是旧值（Environment 已更新，
 * 但普通 {@code @ConfigurationProperties} bean 没有重建），因此加
 * {@code @RefreshScope} 强制在刷新后重建目标 bean。注意：这会让 bean 变成
 * 作用域代理，单元测试如需直接 new 本类仍可用。</p>
 */
@RefreshScope
@Component
@ConfigurationProperties(prefix = "cms.rate-limit")
public class RateLimitProperties {

    /**
     * 按方法覆盖的限流参数；未配置的方法继续使用注解默认值。
     */
    private Map<String, RateLimitOverride> overrides = new LinkedHashMap<>();

    public Map<String, RateLimitOverride> getOverrides() {
        return overrides;
    }

    public void setOverrides(Map<String, RateLimitOverride> overrides) {
        this.overrides = overrides == null ? new LinkedHashMap<>() : overrides;
    }
}
