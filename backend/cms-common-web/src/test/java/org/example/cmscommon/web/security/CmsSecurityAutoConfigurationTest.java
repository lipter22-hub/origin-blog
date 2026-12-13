package org.example.cmscommon.web.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 安全自动装配测试（Step 0.5：两个独立开关）
 *
 * <p>验证开关语义：只在对应属性开启时装配过滤器；开启但缺密钥时启动失败（fail-safe）。</p>
 */
class CmsSecurityAutoConfigurationTest {

    private static final String SECRET = "unit-test-internal-signing-secret-123456";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    CmsInternalSignatureAutoConfiguration.class,
                    CmsHeaderAuthAutoConfiguration.class));

    @Test
    @DisplayName("internal-signing.enabled=true + 密钥齐全 → 签名过滤器装配且禁止 Boot 自动注册")
    void signatureEnabled_shouldRegisterFilter() {
        runner.withPropertyValues(
                        "cms.security.internal-signing.enabled=true",
                        "cms.security.internal-signing.secret=" + SECRET)
                .run(context -> {
                    assertThat(context).hasSingleBean(InternalSignatureFilter.class);
                    assertThat(context.getBean("internalSignatureFilterRegistration",
                            FilterRegistrationBean.class).isEnabled()).isFalse();
                });
    }

    @Test
    @DisplayName("internal-signing 默认关闭 → 不装配签名过滤器")
    void signatureDisabledByDefault_shouldRegisterNothing() {
        runner.withPropertyValues("cms.security.internal-signing.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(InternalSignatureFilter.class));
    }

    @Test
    @DisplayName("fail-safe：开启签名但密钥为空 → 启动失败（不能静默放行）")
    void signatureEnabledWithoutSecret_shouldFailFast() {
        runner.withPropertyValues("cms.security.internal-signing.enabled=true")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    @DisplayName("mode=header → 装配身份过滤器（与签名开关无关）")
    void headerMode_shouldRegisterHeaderFilter() {
        runner.withPropertyValues("cms.security.mode=header")
                .run(context -> {
                    assertThat(context).hasSingleBean(HeaderAuthenticationFilter.class);
                    assertThat(context).doesNotHaveBean(InternalSignatureFilter.class);
                });
    }

    @Test
    @DisplayName("mode=jwt（默认）→ 不装配身份过滤器")
    void jwtMode_shouldNotRegisterHeaderFilter() {
        // 显式设置 mode=jwt：测试不能依赖进程环境变量（mvn 会继承 .env 里的 CMS_SECURITY_MODE）
        runner.withPropertyValues("cms.security.mode=jwt")
                .run(context -> assertThat(context).doesNotHaveBean(HeaderAuthenticationFilter.class));
    }
}
