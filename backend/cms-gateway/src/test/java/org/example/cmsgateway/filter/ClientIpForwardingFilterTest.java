package org.example.cmsgateway.filter;

import org.example.cmsgateway.config.GatewayProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@link ClientIpForwardingFilter} 单元测试：验证 X-Forwarded-For 防伪造边界
 */
class ClientIpForwardingFilterTest {

    private ClientIpForwardingFilter filter;

    @BeforeEach
    void setUp() {
        filter = new ClientIpForwardingFilter(new GatewayProperties());
    }

    private static final class CapturingChain implements GatewayFilterChain {
        private final AtomicReference<ServerHttpRequest> captured = new AtomicReference<>();

        @Override
        public Mono<Void> filter(ServerWebExchange exchange) {
            captured.set(exchange.getRequest());
            return Mono.empty();
        }

        ServerHttpRequest request() {
            return captured.get();
        }
    }

    private ServerHttpRequest runFilter(String remoteIp, String incomingXff) {
        MockServerHttpRequest request;
        if (incomingXff != null) {
            request = MockServerHttpRequest.get("/public/articles")
                    .remoteAddress(new InetSocketAddress(remoteIp, 12345))
                    .header("X-Forwarded-For", incomingXff)
                    .build();
        } else {
            request = MockServerHttpRequest.get("/public/articles")
                    .remoteAddress(new InetSocketAddress(remoteIp, 12345))
                    .build();
        }
        MockServerWebExchange exchange = MockServerWebExchange.from(request);
        CapturingChain chain = new CapturingChain();
        filter.filter(exchange, chain).block();
        return chain.request();
    }

    @Test
    @DisplayName("直连客户端：伪造的 X-Forwarded-For 必须被真实远端 IP 覆盖")
    void directClient_shouldOverwriteSpoofedXff() {
        ServerHttpRequest request = runFilter("203.0.113.10", "1.2.3.4");

        assertEquals("203.0.113.10", request.getHeaders().getFirst("X-Forwarded-For"));
        assertEquals("203.0.113.10", request.getHeaders().getFirst("X-Real-IP"));
    }

    @Test
    @DisplayName("直连客户端：伪造多段 XFF 也只保留真实远端 IP")
    void directClient_shouldDropSpoofedChain() {
        ServerHttpRequest request = runFilter("203.0.113.10", "1.2.3.4, 5.6.7.8");

        assertEquals("203.0.113.10", request.getHeaders().getFirst("X-Forwarded-For"));
    }

    @Test
    @DisplayName("局域网直连客户端也不能伪造 XFF（默认只信任 Docker 网段）")
    void lanClient_shouldNotBeTrustedByDefault() {
        ServerHttpRequest request = runFilter("192.168.1.10", "1.2.3.4");

        assertEquals("192.168.1.10", request.getHeaders().getFirst("X-Forwarded-For"));
        assertEquals("192.168.1.10", request.getHeaders().getFirst("X-Real-IP"));
    }

    @Test
    @DisplayName("可信代理（Docker 私网/Caddy）：保留 Caddy 传入的真实客户端 IP 链")
    void trustedProxy_shouldKeepIncomingXff() {
        ServerHttpRequest request = runFilter("172.18.0.2", "203.0.113.9");

        assertEquals("203.0.113.9", request.getHeaders().getFirst("X-Forwarded-For"));
    }

    @Test
    @DisplayName("可信代理未带 XFF：回退为代理地址，避免下游拿到空的 XFF")
    void trustedProxyWithoutXff_shouldFallbackToRemote() {
        ServerHttpRequest request = runFilter("172.18.0.2", null);

        assertEquals("172.18.0.2", request.getHeaders().getFirst("X-Forwarded-For"));
        assertEquals("172.18.0.2", request.getHeaders().getFirst("X-Real-IP"));
    }

    @Test
    @DisplayName("无远端地址：不抛异常，原样放行")
    void missingRemoteAddress_shouldPassThrough() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/public/articles").build());
        CapturingChain chain = new CapturingChain();

        filter.filter(exchange, chain).block();

        assertNull(chain.request().getHeaders().getFirst("X-Forwarded-For"));
    }

    @Test
    @DisplayName("过滤器顺序必须早于 JwtGlobalFilter（HIGHEST_PRECEDENCE + 10）")
    void order_shouldRunBeforeJwtFilter() {
        assertEquals(Ordered.HIGHEST_PRECEDENCE + 5, filter.getOrder());
    }
}
