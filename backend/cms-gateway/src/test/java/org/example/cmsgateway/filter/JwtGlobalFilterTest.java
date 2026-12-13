package org.example.cmsgateway.filter;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.example.cmsadmin.common.web.GatewayHeaders;
import org.example.cmsadmin.common.web.InternalSignature;
import org.example.cmsgateway.config.GatewayProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link JwtGlobalFilter} 的单元测试（Step 0.5：令牌 → 签名）
 *
 * <h3>这里测的是"网关的安全边界"</h3>
 * <p>
 * 真正会出事的情况：没带 token 就放过去、伪造的 identity header 没被剥离、
 * 过期 token 还能用、<b>签发给下游的签名不合法</b>（下游会全部 401）。
 * </p>
 */
class JwtGlobalFilterTest {

    private static final String JWT_SECRET = "unit-test-gateway-jwt-secret-0123456789abcdef";
    private static final String SIGNING_SECRET = "unit-test-gateway-signing-secret-0123456789";

    private JwtGlobalFilter filter;
    private SecretKey key;

    @BeforeEach
    void setUp() {
        GatewayProperties properties = new GatewayProperties();
        properties.getJwt().setSecret(JWT_SECRET);
        properties.getInternalSigning().setSecret(SIGNING_SECRET);
        filter = new JwtGlobalFilter(properties);
        ReflectionTestUtils.invokeMethod(filter, "init");
        key = Keys.hmacShaKeyFor(JWT_SECRET.getBytes(StandardCharsets.UTF_8));
    }

    /** 记录转发时最终发出去的请求 */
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

    /** 断言请求上带了合法签名（网关作为签发方的核心契约） */
    private void assertSignedFor(ServerHttpRequest request) {
        String ts = request.getHeaders().getFirst(InternalSignature.HEADER_TS);
        String nonce = request.getHeaders().getFirst(InternalSignature.HEADER_NONCE);
        String signature = request.getHeaders().getFirst(InternalSignature.HEADER_SIGNATURE);
        assertNotNull(ts, "必须带签名时间");
        assertNotNull(nonce, "必须带 nonce");
        assertNotNull(signature, "必须带签名");
        assertTrue(InternalSignature.verify(SIGNING_SECRET, request.getMethod().name(),
                request.getURI().getPath(), request.getURI().getRawQuery(),
                Long.parseLong(ts), nonce, signature),
                "下游用同一密钥必须能验签通过（否则下游全 401）");
    }

    @Test
    @DisplayName("反向 1：无 token 访问受保护路径 → 401，不转发")
    void protectedPathWithoutToken_shouldBeRejected() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/user/page").build());
        CapturingChain chain = new CapturingChain();

        filter.filter(exchange, chain).block();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        assertNull(chain.request(), "没有 token 时不能转发到后端");
    }

    @Test
    @DisplayName("反向 2：过期 token → 401")
    void expiredToken_shouldBeRejected() {
        String expired = Jwts.builder()
                .subject("admin")
                .claim("uid", 1L)
                .claim("role", "admin")
                .issuedAt(new Date(System.currentTimeMillis() - 7200_000))
                .expiration(new Date(System.currentTimeMillis() - 3600_000))
                .signWith(key)
                .compact();
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/user/page")
                        .header("Authorization", "Bearer " + expired)
                        .build());
        CapturingChain chain = new CapturingChain();

        filter.filter(exchange, chain).block();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        assertNull(chain.request());
    }

    @Test
    @DisplayName("合法 token → 注入可信身份 + 合法签名，并剥离客户端伪造 header")
    void validToken_shouldInjectIdentityAndValidSignature() {
        String valid = Jwts.builder()
                .subject("admin")
                .claim("uid", 7L)
                .claim("role", "admin")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3_600_000))
                .signWith(key)
                .compact();
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/user/page")
                        .header("Authorization", "Bearer " + valid)
                        // 客户端伪造：必须被剥离后覆盖
                        .header(GatewayHeaders.USER_ID, "999")
                        .header(GatewayHeaders.USER_ROLE, "user")
                        .header(InternalSignature.HEADER_TS, "1")
                        .header(InternalSignature.HEADER_NONCE, "forged")
                        .header(InternalSignature.HEADER_SIGNATURE, "forged")
                        .build());
        CapturingChain chain = new CapturingChain();

        filter.filter(exchange, chain).block();

        assertNotNull(chain.request(), "合法 token 应放行");
        var headers = chain.request().getHeaders();
        assertEquals("7", headers.getFirst(GatewayHeaders.USER_ID), "身份必须以 token 为准");
        assertEquals("admin", headers.getFirst(GatewayHeaders.USER_ROLE), "角色必须以 token 为准");
        assertEquals("admin", headers.getFirst(GatewayHeaders.USER_NAME));
        assertSignedFor(chain.request());
    }

    @Test
    @DisplayName("公开路径无 token → 放行，且同样带签名（后端签名校验要求）")
    void publicPathWithoutToken_shouldPassWithSignature() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/public/articles").build());
        CapturingChain chain = new CapturingChain();

        filter.filter(exchange, chain).block();

        assertNotNull(chain.request(), "公开路径必须放行");
        assertSignedFor(chain.request());
        assertNull(chain.request().getHeaders().getFirst(GatewayHeaders.USER_ID), "匿名请求不应有身份 header");
    }

    @Test
    @DisplayName("公开路径带过期 token → 当匿名放行（不卡住页面），仍有签名")
    void publicPathWithExpiredToken_shouldPassAsAnonymous() {
        String expired = Jwts.builder()
                .subject("admin")
                .claim("uid", 1L)
                .claim("role", "admin")
                .issuedAt(new Date(System.currentTimeMillis() - 7200_000))
                .expiration(new Date(System.currentTimeMillis() - 3600_000))
                .signWith(key)
                .compact();
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/public/articles")
                        .header("Authorization", "Bearer " + expired)
                        .build());
        CapturingChain chain = new CapturingChain();

        filter.filter(exchange, chain).block();

        assertNotNull(chain.request(), "公开路径不应因过期 token 被拦");
        assertSignedFor(chain.request());
    }

    @Test
    @DisplayName("配置缺失应 fail-fast：JWT 密钥为空 / 签名密钥为空")
    void missingConfig_shouldFailFast() {
        GatewayProperties noJwt = new GatewayProperties();
        noJwt.getInternalSigning().setSecret(SIGNING_SECRET);
        assertThrows(IllegalStateException.class,
                () -> ReflectionTestUtils.invokeMethod(new JwtGlobalFilter(noJwt), "init"));

        GatewayProperties noSigning = new GatewayProperties();
        noSigning.getJwt().setSecret(JWT_SECRET);
        assertThrows(IllegalStateException.class,
                () -> ReflectionTestUtils.invokeMethod(new JwtGlobalFilter(noSigning), "init"));
    }

    @Test
    @DisplayName("未知路径不在白名单 → 无 token 时同样 401")
    void unknownPathWithoutToken_shouldBeRejected() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/does-not-exist").build());
        CapturingChain chain = new CapturingChain();

        filter.filter(exchange, chain).block();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        assertNull(chain.request());
    }
}
