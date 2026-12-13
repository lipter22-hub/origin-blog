package org.example.cmsuser.config;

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
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * 用户域安全配置（阶段 4.4，标准约定 §2）。
 *
 * <h3>与其它服务的区别</h3>
 * <p>本服务除了管理端接口外，还承载**登录入口**（`/auth/**`、`/public/auth/**`），
 * 因此这两类路径必须放行（登录前当然没有身份）；`/internal/**` 只接受 HMAC 签名。</p>
 *
 * <p>注意：JWT 的**签发**仍在 admin BFF（决策 D1），本服务只做凭证校验与用户数据。</p>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class UserSecurityConfig {

    /**
     * CORS 配置（与主站/交互域一致）：管理端 5173 / 用户端 5174 直连网关时需要跨域头
     *
     * @return CORS 配置源
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:5173", "http://localhost:5174"));
        config.setAllowedMethods(List.of("*"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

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
     * ① 先验内部签名（防绕过）→ ② 还原 header 身份 → ③ 按路径放行登录/内部接口，其余 authenticated
     *
     * @param http                        Spring Security 的 HTTP 安全构建器
     * @param signatureFilters            签名校验过滤器（自动装配提供）
     * @param headerAuthenticationFilters 身份还原过滤器（自动装配提供）
     * @return 业务过滤链
     * @throws Exception 构建失败
     */
    @Bean
    public SecurityFilterChain userSecurityFilterChain(HttpSecurity http,
                                                       ObjectProvider<InternalSignatureFilter> signatureFilters,
                                                       ObjectProvider<HeaderAuthenticationFilter> headerAuthenticationFilters) throws Exception {
        InternalSignatureFilter signatureFilter = signatureFilters.getIfAvailable();
        HeaderAuthenticationFilter headerAuthFilter = headerAuthenticationFilters.getIfAvailable();
        if (signatureFilter == null) {
            throw new IllegalStateException(
                    "cms-user-service 必须开启内部签名校验："
                            + "请检查 cms.security.internal-signing.enabled / secret");
        }

        http.csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/error").permitAll()
                        // 内部接口：由签名过滤器强制 HMAC（不需要用户身份）
                        .requestMatchers("/internal/**").permitAll()
                        // 登录入口（管理员端 /auth/**、用户端 /public/auth/**）：登录前无身份
                        .requestMatchers("/auth/**", "/public/auth/**").permitAll()
                        // 其余管理接口需要网关身份
                        .anyRequest().authenticated())
                .addFilterBefore(signatureFilter, UsernamePasswordAuthenticationFilter.class);
        if (headerAuthFilter != null) {
            http.addFilterAfter(headerAuthFilter,
                    org.example.cmscommon.web.security.InternalSignatureFilter.class);
        }
        return http.build();
    }
}
