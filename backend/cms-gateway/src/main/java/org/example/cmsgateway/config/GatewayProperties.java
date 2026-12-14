package org.example.cmsgateway.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * 网关配置（阶段 3.3）
 *
 * <p>所有"策略性"的东西都放到 yml（而不是写死在代码里）：</p>
 * <ul>
 *   <li>哪些路径不需要登录（{@code public-paths}）—— 与后端 {@code SecurityConfig} 的 permitAll 保持一致</li>
 *   <li>签名密钥（{@code internal-signing.secret}）—— 网关签、下游验，拒绝绕过网关的直连</li>
 *   <li>JWT 密钥（{@code jwt.secret}）—— 与主站签发端一致</li>
 * </ul>
 *
 * <p>后续阶段 5 把这几个值搬到 Nacos Config，代码不用改（属性名就是契约）。</p>
 */
@Data
@ConfigurationProperties(prefix = "cms.gateway")
public class GatewayProperties {

    /**
     * 不需要 JWT 的路径（Ant 风格）。
     * <p>
     * ⚠️ 这份清单必须和后端 {@code SecurityConfig} 的 {@code permitAll()} 保持一致：
     * 网关多放行 = 后端仍会 401（无害）；网关少放行 = 公开页面打不开（有害）。
     * 所以以"后端允许的为准"。
     * </p>
     */
    private List<String> publicPaths = List.of(
            "/public/**",
            "/auth/**",
            "/ws/**",
            "/sitemap.xml",
            "/robots.txt",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/v3/api-docs/**",
            "/error"
    );

    /**
     * 可信反向代理地址/网段（精确 IP 或 IPv4 CIDR，逗号分隔）。
     * <p>
     * 只有来自这些地址的请求，网关才保留其传入的 {@code X-Forwarded-For}：
     * 生产由 Caddy 覆盖该头后转发（Caddy 在 Docker 私网内），本地直连网关时
     * 客户端自带的 XFF 一律丢弃，防止伪造客户端 IP 绕过限流、污染访问日志。
     * </p>
     */
    private List<String> trustedProxies = List.of("172.16.0.0/12");

    /**
     * 内网调用签名配置（Step 0.5：替代静态内部令牌）。
     * <p>为空时启动失败（避免"网关开了、下游没开"这种半吊子状态）。</p>
     */
    private InternalSigning internalSigning = new InternalSigning();

    /**
     * 签名配置
     */
    @Data
    public static class InternalSigning {
        /** 与所有服务共享的密钥（≥32 字节随机串，环境变量 INTERNAL_SIGNING_SECRET） */
        private String secret;
    }

    /**
     * JWT 配置
     */
    private Jwt jwt = new Jwt();

    /**
     * JWT 相关
     */
    @Data
    public static class Jwt {
        /** 与主站签发端一致的 HS256 密钥（≥32 字节） */
        private String secret;
    }
}
