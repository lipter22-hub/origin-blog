package org.example.cmscontent.config;

import org.example.cmscommon.web.security.HeaderAuthenticationFilter;
import org.example.cmscommon.web.security.InternalSignatureFilter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.actuate.autoconfigure.security.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * 内容域安全配置（Step 1 骨架，标准约定 §2）
 *
 * <h3>和主站的区别：这里【不】解析 JWT</h3>
 * <p>
 * 认证在网关完成，本服务只做两件事：
 * </p>
 * <ol>
 *   <li>校验内部签名（确认请求确实来自网关/可信服务，防绕过直连）</li>
 *   <li>把网关注入的 {@code X-User-*} 还原成 {@code SecurityContext} 身份</li>
 * </ol>
 * <p>
 * 具体接口的权限用 {@code @PreAuthorize}（方法级），HTTP 层放行交给上面的两道过滤器。
 * </p>
 *
 * <h3>为什么管理端口单独一条链</h3>
 * <p>
 * 与主站 8082 相同的踩坑：Actuator 在独立端口，但 Spring Security 的过滤链照样作用在它上面。
 * 不给管理端口单独放行的话，Prometheus 抓取会 403。管理端口开发期绑 0.0.0.0（容器内 Prometheus 要抓），
 * 生产必须绑 127.0.0.1。
 * </p>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class ContentSecurityConfig {

    /**
     * 管理端口过滤链：只匹配 Actuator 端点，全部放行（端口本身已隔离）
     *
     * @param http Spring Security 的 HTTP 安全构建器
     * @return 管理端口过滤链
     * @throws Exception 构建失败
     */
    @Bean
    @Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE)
    public SecurityFilterChain managementSecurityFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher(EndpointRequest.toAnyEndpoint())
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .csrf(csrf -> csrf.disable());
        return http.build();
    }

    /**
     * 业务端口过滤链：
     * ① 先验内部签名（防绕过）→ ② 再还原 header 身份 → ③ 交给 @PreAuthorize 做方法级鉴权
     *
     * @param http                      Spring Security 的 HTTP 安全构建器
     * @param signatureFilters          签名校验过滤器（自动装配提供）
     * @param headerAuthenticationFilters 身份还原过滤器（自动装配提供）
     * @return 业务过滤链
     * @throws Exception 构建失败
     */
    @Bean
    public SecurityFilterChain contentSecurityFilterChain(HttpSecurity http,
                                                          ObjectProvider<InternalSignatureFilter> signatureFilters,
                                                          ObjectProvider<HeaderAuthenticationFilter> headerAuthenticationFilters) throws Exception {
        InternalSignatureFilter signatureFilter = signatureFilters.getIfAvailable();
        HeaderAuthenticationFilter headerAuthFilter = headerAuthenticationFilters.getIfAvailable();
        if (signatureFilter == null) {
            throw new IllegalStateException(
                    "cms-content-service 必须开启内部签名校验："
                            + "请检查 cms.security.internal-signing.enabled / secret");
        }

        http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 错误页放行（避免匿名请求在异常转发时被二次拦截）
                        .requestMatchers("/error").permitAll()
                        // 内部接口：由签名过滤器强制 HMAC（除签名外不需要用户身份）
                        .requestMatchers("/internal/**").permitAll()
                        // P0 决策（2026-11-17）：/public/** 公开读接口全部留在 admin BFF；
                        // 内容域不暴露公开接口（故不放开 /public/** 匿名访问）。
                        .anyRequest().authenticated())
                .addFilterBefore(signatureFilter, UsernamePasswordAuthenticationFilter.class);
        if (headerAuthFilter != null) {
            http.addFilterAfter(headerAuthFilter,
                    org.example.cmscommon.web.security.InternalSignatureFilter.class);
        }
        return http.build();
    }
}
