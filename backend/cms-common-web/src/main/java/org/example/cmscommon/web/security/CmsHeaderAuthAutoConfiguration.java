package org.example.cmscommon.web.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;

/**
 * 身份还原的自动装配（Step 0.5，从原 CmsWebSecurityAutoConfiguration 拆出）
 *
 * <h3>它提供什么</h3>
 * <p>
 * 当 {@code cms.security.mode=header} 时注册 {@link HeaderAuthenticationFilter}：
 * 把网关注入的 {@code X-User-*} 还原成 {@code SecurityContext} 里的认证信息。
 * </p>
 *
 * <h3>为什么必须显式开</h3>
 * <p>
 * 信任 header 等于信任网关注入。没网关时开启 = 任何人直连服务、自编 header 就能提权。
 * 所以默认 {@code mode=jwt}（服务自己解析 JWT），切网关时才改 header。
 * </p>
 */
@Slf4j
@AutoConfiguration
@ConditionalOnProperty(name = "cms.security.mode", havingValue = "header")
@EnableConfigurationProperties(CmsSecurityProperties.class)
public class CmsHeaderAuthAutoConfiguration {

    /**
     * 身份还原过滤器：X-User-* → SecurityContext
     *
     * @return 身份过滤器
     */
    @Bean
    @ConditionalOnMissingBean
    public HeaderAuthenticationFilter headerAuthenticationFilter() {
        log.info("启用 header 身份模式：从网关注入的 X-User-* 还原认证信息");
        return new HeaderAuthenticationFilter(new HeaderUserPrincipalFactory());
    }

    /**
     * 禁止 Boot 自动注册身份过滤器（它必须由 SecurityConfig 插进 Security 链）
     *
     * @param filter 过滤器
     * @return 已禁用自动注册的登记信息
     */
    @Bean
    public FilterRegistrationBean<HeaderAuthenticationFilter> headerAuthenticationFilterRegistration(
            HeaderAuthenticationFilter filter) {
        FilterRegistrationBean<HeaderAuthenticationFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
}
