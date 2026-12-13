package org.example.cmsadmin.common.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Nacos 配置绑定单测（阶段 5.1）：确认 record 形式的 override 能被 Spring Binder 绑定，
 * 避免“配置发布成功、启动时却绑不上”的静默失败。
 */
class RateLimitPropertiesTest {

    @Test
    @DisplayName("cms.rate-limit.overrides 能绑定为 Map<String, RateLimitOverride>")
    void bindsOverrideMap() {
        MockEnvironment environment = new MockEnvironment();
        // 必须用扁平 property name（与 Nacos 解析后的形式一致），不能只测 [bracket] 写法：
        // Binder 对扁平 key 里的 '#' 会静默丢弃，真实故障就是 map key 变成 PublicArticleControllerlist。
        environment.setProperty("cms.rate-limit.overrides.PublicArticleController-list.capacity", "2");
        environment.setProperty("cms.rate-limit.overrides.PublicArticleController-list.refill-rate", "1");
        environment.setProperty("cms.rate-limit.overrides.PublicArticleController-list.refill-period", "60");

        RateLimitProperties properties = Binder.get(environment)
                .bind("cms.rate-limit", Bindable.of(RateLimitProperties.class))
                .orElseThrow(() -> new IllegalStateException("cms.rate-limit 绑定失败"));

        RateLimitOverride override = properties.getOverrides().get("PublicArticleController-list");
        assertNotNull(override, "override 未绑定成功");
        assertEquals(2L, override.capacity());
        assertEquals(1L, override.refillRate());
        assertEquals(60L, override.refillPeriod());
    }
}
