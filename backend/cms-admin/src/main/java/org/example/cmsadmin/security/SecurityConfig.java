package org.example.cmsadmin.security;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.autoconfigure.security.servlet.EndpointRequest;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.boot.actuate.info.InfoEndpoint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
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


@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig {


    /**
     * 阶段 3.3：鉴权模式开关。
     * <ul>
     *   <li>{@code jwt}（默认，无网关时）：本服务解析 JWT</li>
     *   <li>{@code header}（网关上线后）：信任网关注入的 X-User-*，并校验内部签名（Step 0.5）</li>
     * </ul>
     * 两者必须互斥，否则会出现"身份时有时无"。
     */
    @Value("${cms.security.mode:jwt}")
    private String securityMode;

    /** header 模式下由 cms-common-web 的自动装配提供；jwt 模式下不存在 */
    private final ObjectProvider<org.example.cmscommon.web.security.InternalSignatureFilter> internalSignatureFilterProvider;
    private final ObjectProvider<org.example.cmscommon.web.security.HeaderAuthenticationFilter> headerAuthenticationFilterProvider;

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:5173", "http://localhost:5174")); // 管理端 + 用户端
        config.setAllowedMethods(List.of("*"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    /**
     * 监控端口专用过滤链（阶段 0.2）。
     *
     * <p>只匹配【管理端口 8082】上的 Actuator 端点，全部放行。
     * 业务端口 8081 上的任何请求都不会匹配到这条链，所以这里放行
     * 不会让业务接口裸奔。</p>
     *
     * <p>为什么必须单独写一条链（实测踩过的坑）：
     * 一开始以为 {@code management.server.port: 8082} 会让 Actuator 脱离
     * Spring Security，于是把原来的 /actuator/** 规则删了。结果是
     * 8082/actuator/prometheus 返回【403】—— 响应头里带着
     * {@code X-Content-Type-Options} / {@code X-Frame-Options} 这些
     * Spring Security 特有的头，证明 springSecurityFilterChain 同样作用在
     * 管理端口上（沿用父上下文的过滤器注册），请求落到了
     * {@code anyRequest().authenticated()} 上被拦掉。</p>
     *
     * <p>{@link EndpointRequest#toAnyEndpoint()} 内部用的是
     * {@code PortMapper} 解析出的【运行时管理端口】，所以这条链天然只在 8082 生效，
     * 端口改了也不用改代码。它同时要求 {@code management.server.port} 必须配置，
     * 否则匹配不到任何请求。</p>
     *
     * <p>代价：8082 上不再有"认证用户"的概念，{@code show-details: when-authorized}
     * 永远拿不到详情。需要看逐组件健康状态就临时查 8081（带 token）或把
     * health 的 details 改成 always。</p>
     *
     * @param http Spring Security 的 HTTP 安全构建器
     * @return 只作用于管理端口的过滤链
     * @throws Exception 构建失败时抛出
     */
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public SecurityFilterChain managementSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher(EndpointRequest.toAnyEndpoint())
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                // 管理端口只被同机/内网的 Prometheus 读取，浏览器不会带 Cookie 来访问，
                // 不存在 CSRF 攻击面；而且 /actuator/** 的写方法（如 shutdown）本来就没暴露
                .csrf(csrf -> csrf.disable());
        return http.build();
    }

    /**
     * 内部接口专用安全链（`/internal/**`，Step 2b-5）
     *
     * <h3>为什么单独一条链</h3>
     * <p>
     * 内部接口不是给浏览器用的：它没有用户 JWT，但要校验"请求来自可信服务"，
     * 就必须**强制**走内部 HMAC 签名过滤器。单独一条链可以保证：
     * </p>
     * <ul>
     *   <li>无论 cms.security.mode 是 header 还是 jwt，`/internal/**` 都必须带签名（否则 401）</li>
     *   <li>不需要用户身份（permitAll 是相对"已过签名校验"而言）</li>
     *   <li>不会影响业务链（filterChain）的 JWT/header 逻辑</li>
     * </ul>
     * <p>
     * ⚠️ 网关路由里永远不能出现 `/internal/**`（外部无法访问，已验证 404）。
     * </p>
     *
     * @param http Spring Security 配置
     * @return 内部接口安全链
     */
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE + 1)
    public SecurityFilterChain internalApiSecurityFilterChain(HttpSecurity http) throws Exception {
        var signatureFilter = internalSignatureFilterProvider.getIfAvailable();
        if (signatureFilter == null) {
            throw new IllegalStateException(
                    "cms.security.internal-signing.enabled=true 时会走这里，但 cms-common-web 的签名过滤器没有装配上："
                            + "请检查是否依赖 cms-common-web、以及 cms.security.internal-signing.secret 是否配置");
        }
        http
                .securityMatcher("/internal/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .addFilterBefore(signatureFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }


    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource())) // 启用 CORS
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/auth/**").permitAll()
                        .requestMatchers("/public/**").permitAll()
                        .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/ws/**").permitAll()
                        .requestMatchers("/sitemap.xml", "/robots.txt").permitAll()
                        // 这里【没有】任何 /actuator/** 规则，这是故意的，但必须配上面那条
                        // managementSecurityFilterChain 一起看：
                        //   业务链路（本方法）   → 只管 8081，全部要认证，无监控例外
                        //   监控链路（上面的方法）→ 只管 8082 上的 /actuator/**，全部放行
                        // 只删规则、不给管理端口单独开链，Prometheus 会拿到 403（实测过）。
                        .anyRequest().authenticated()
                );

        // 阶段 3.3：两种模式互斥挂载
        if ("header".equalsIgnoreCase(securityMode)) {
            // 网关模式：先验内部签名（防绕过），再按 header 还原身份（Step 0.5 顺序）
            var signatureFilter = internalSignatureFilterProvider.getIfAvailable();
            var headerAuthFilter = headerAuthenticationFilterProvider.getIfAvailable();
            if (signatureFilter == null || headerAuthFilter == null) {
                throw new IllegalStateException(
                        "cms.security.mode=header 但 cms-common-web 的过滤器没有装配上："
                                + "请检查是否依赖 cms-common-web、"
                                + "以及 cms.security.internal-signing.enabled/secret 是否配置");
            }
            http.addFilterBefore(signatureFilter, UsernamePasswordAuthenticationFilter.class)
                    .addFilterAfter(headerAuthFilter,
                            org.example.cmscommon.web.security.InternalSignatureFilter.class);
        } else {
            // 4.4-D：admin 改为网关唯一入口，不再支持本机解析 JWT
            throw new IllegalStateException("admin 仅支持 cms.security.mode=header（网关入口）");
        }
        return http.build();
    }

}
