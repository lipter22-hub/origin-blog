package org.example.cmsgateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.example.cmsgateway.config.GatewayProperties;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.util.List;

/**
 * 客户端 IP 转发头规范化过滤器
 *
 * <p>
 * 背景：Spring Cloud Gateway 默认的 {@code XForwardedHeadersFilter} 会把远端地址
 * 追加到客户端自带的 {@code X-Forwarded-For} 后面，而后端限流/日志取的是第一段。
 * 本地直连网关时，客户端可以伪造 {@code X-Forwarded-For: 1.2.3.4} 让每次请求
 * 都落到不同限流桶（或伪造访问来源）。
 * </p>
 *
 * <p>
 * 策略：只有来自可信反向代理（默认 Docker 私网，即 Caddy）的请求才保留其 XFF；
 * 其余来源一律用实际远端 IP 覆盖 XFF。生产 Caddy 已通过
 * {@code header_up X-Forwarded-For {remote_host}} 覆盖该头，因此可安全保留真实客户端 IP。
 * </p>
 */
@Slf4j
@Component
public class ClientIpForwardingFilter implements GlobalFilter, Ordered {

    private static final String HEADER_X_FORWARDED_FOR = "X-Forwarded-For";
    private static final String HEADER_X_REAL_IP = "X-Real-IP";

    private final GatewayProperties properties;

    public ClientIpForwardingFilter(GatewayProperties properties) {
        this.properties = properties;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        InetSocketAddress remoteAddress = request.getRemoteAddress();
        if (remoteAddress == null) {
            return chain.filter(exchange);
        }
        String remoteIp = remoteAddress.getAddress() != null
                ? remoteAddress.getAddress().getHostAddress()
                : remoteAddress.getHostString();
        if (!StringUtils.hasText(remoteIp)) {
            return chain.filter(exchange);
        }

        String incomingXff = request.getHeaders().getFirst(HEADER_X_FORWARDED_FOR);
        // 可信代理（Caddy）已覆盖 XFF：保留其传入的客户端 IP 链
        if (isTrustedProxy(remoteIp) && StringUtils.hasText(incomingXff)) {
            return chain.filter(exchange);
        }

        // 直连客户端（或可信代理没给 XFF）：忽略传入值，使用实际远端 IP
        ServerHttpRequest mutated = request.mutate()
                .headers(headers -> {
                    headers.set(HEADER_X_FORWARDED_FOR, remoteIp);
                    headers.set(HEADER_X_REAL_IP, remoteIp);
                })
                .build();
        return chain.filter(exchange.mutate().request(mutated).build());
    }

    @Override
    public int getOrder() {
        // 早于 JwtGlobalFilter（HIGHEST_PRECEDENCE + 10）执行
        return Ordered.HIGHEST_PRECEDENCE + 5;
    }

    /**
     * 判断远端地址是否属于可信代理（精确 IP 或 IPv4 CIDR）
     */
    private boolean isTrustedProxy(String remoteIp) {
        List<String> trusted = properties.getTrustedProxies();
        if (trusted == null) {
            return false;
        }
        for (String rule : trusted) {
            if (!StringUtils.hasText(rule)) {
                continue;
            }
            String normalized = rule.trim();
            if (normalized.contains("/")) {
                if (inCidr(remoteIp, normalized)) {
                    return true;
                }
            } else if (normalized.equals(remoteIp)) {
                return true;
            }
        }
        return false;
    }

    private boolean inCidr(String ip, String cidr) {
        String[] parts = cidr.split("/", 2);
        if (parts.length != 2) {
            log.warn("忽略非法可信代理网段: {}", cidr);
            return false;
        }
        Long address = parseIpv4(ip);
        Long network = parseIpv4(parts[0]);
        if (address == null || network == null) {
            return false;
        }
        int prefix;
        try {
            prefix = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            log.warn("忽略非法可信代理网段: {}", cidr);
            return false;
        }
        if (prefix < 0 || prefix > 32) {
            log.warn("忽略非法可信代理网段: {}", cidr);
            return false;
        }
        long mask = prefix == 0 ? 0L : (0xFFFFFFFFL << (32 - prefix)) & 0xFFFFFFFFL;
        return (address & mask) == (network & mask);
    }

    /**
     * 解析 IPv4 文本为无符号 32 位整数；非 IPv4 返回 null
     */
    private Long parseIpv4(String ip) {
        if (ip == null || !ip.matches("\\d{1,3}(\\.\\d{1,3}){3}")) {
            return null;
        }
        String[] parts = ip.split("\\.");
        long value = 0;
        for (String part : parts) {
            int octet = Integer.parseInt(part);
            if (octet < 0 || octet > 255) {
                return null;
            }
            value = (value << 8) | octet;
        }
        return value;
    }
}
