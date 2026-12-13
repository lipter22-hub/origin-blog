package org.example.cmsgateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.web.GatewayHeaders;
import org.example.cmsadmin.common.web.InternalSignature;
import org.example.cmsgateway.config.GatewayProperties;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * JWT 全局过滤器（阶段 3.3 / D2，Step 0.5 升级为签名）—— 网关的核心
 *
 * <h3>它做四件事，顺序不能乱</h3>
 * <ol>
 *   <li><b>剥离</b>客户端可能伪造的 {@code X-User-*} 和签名 header
 *       —— 不剥离的话，客户端自带 {@code X-User-Role: admin} 等于提权</li>
 *   <li>校验 JWT（公开路径除外）</li>
 *   <li>注入可信身份 header + <b>一次性 HMAC 签名</b></li>
 *   <li>补 {@code X-Request-Id}（排障时把网关日志和服务日志串起来）</li>
 * </ol>
 *
 * <h3>为什么白名单路径也要签名</h3>
 * <p>
 * 后端开启签名校验后，<b>所有</b>请求都要带签名（否则连 {@code /public/**} 都会 401）。
 * 白名单只表示"不要求登录"，不表示"不签名"。
 * </p>
 *
 * <h3>Step 0.5：为什么从静态令牌改成签名</h3>
 * <p>
 * 静态令牌泄露后永久有效、无法防重放。签名每次请求都不同：
 * 时间戳 + 一次性 nonce + HMAC(method+path+ts+nonce)，下游按时间窗和 nonce 去重校验。
 * 详见 {@link InternalSignature}。
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtGlobalFilter implements GlobalFilter, Ordered {

    private final GatewayProperties properties;
    private final AntPathMatcher matcher = new AntPathMatcher();

    private SecretKey key;

    /**
     * 启动即校验配置，避免"跑起来才发现密钥是空的"
     */
    @PostConstruct
    void init() {
        if (!StringUtils.hasText(properties.getJwt().getSecret())) {
            throw new IllegalStateException("cms.gateway.jwt.secret 未配置（应从环境变量 JWT_SECRET 注入）");
        }
        if (!StringUtils.hasText(properties.getInternalSigning().getSecret())) {
            throw new IllegalStateException(
                    "cms.gateway.internal-signing.secret 未配置（应从环境变量 INTERNAL_SIGNING_SECRET 注入）");
        }
        if (properties.getInternalSigning().getSecret().length() < 32) {
            throw new IllegalStateException(
                    "cms.gateway.internal-signing.secret 太短（至少 32 字符）：请使用 ≥32 字节随机串");
        }
        this.key = Keys.hmacShaKeyFor(properties.getJwt().getSecret().getBytes(StandardCharsets.UTF_8));
        log.info("网关已启动：JWT 校验 + 内部签名注入（白名单 {} 条）", properties.getPublicPaths().size());
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // ① 无论什么路径，先剥离客户端伪造的身份/签名 header
        ServerHttpRequest.Builder builder = request.mutate().headers(headers -> {
            headers.remove(GatewayHeaders.USER_ID);
            headers.remove(GatewayHeaders.USER_NAME);
            headers.remove(GatewayHeaders.USER_ROLE);
            headers.remove(GatewayHeaders.USER_ROLE_ID);
            headers.remove(GatewayHeaders.USER_AVATAR);
            headers.remove(GatewayHeaders.USER_NICKNAME);
            headers.remove(InternalSignature.HEADER_TS);
            headers.remove(InternalSignature.HEADER_NONCE);
            headers.remove(InternalSignature.HEADER_SIGNATURE);
        });
        // 添加响应头
        addCommonHeaders(exchange);

        // ② 预检请求直接放行（浏览器不带 Authorization，但需要 CORS 响应头）
        // 如果一直走的是Vite 不是在浏览器直接访问8080的话一般不会触发这个 因为有vite的反向代理
        if (HttpMethod.OPTIONS.equals(request.getMethod())) {
            return forwardWithSignature(builder, request.getMethod().name(), path,
                request.getURI().getRawQuery(), exchange, chain, null);
        }

        boolean publicPath = isPublic(path);
        String token = resolveToken(request);

        if (!StringUtils.hasText(token)) {
            if (publicPath) {
                // 公开页面：允许匿名，但同样要签名（后端开启签名校验后这是硬要求）
                return forwardWithSignature(builder, request.getMethod().name(), path,
                request.getURI().getRawQuery(), exchange, chain, null);
            }
            return reject(exchange, HttpStatus.UNAUTHORIZED, "请先登录");
        }

        Claims claims;
        try {
            claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        } catch (ExpiredJwtException e) {
            // 公开路径带了过期 token：当匿名处理，不要卡住页面
            if (publicPath) {
                return forwardWithSignature(builder, request.getMethod().name(), path,
                request.getURI().getRawQuery(), exchange, chain, null);
            }
            return reject(exchange, HttpStatus.UNAUTHORIZED, "登录已过期，请重新登录");
        } catch (JwtException | IllegalArgumentException e) {
            if (publicPath) {
                return forwardWithSignature(builder, request.getMethod().name(), path,
                request.getURI().getRawQuery(), exchange, chain, null);
            }
            log.warn("非法的 JWT: path={}, reason={}", path, e.getMessage());
            return reject(exchange, HttpStatus.UNAUTHORIZED, "无效的凭证");
        }

        // ③ 注入可信身份 + 签名
        Number uid = claims.get("uid", Number.class);
        String role = claims.get("role", String.class);
        String username = claims.getSubject();
        if (uid == null || !StringUtils.hasText(role) || !StringUtils.hasText(username)) {
            return reject(exchange, HttpStatus.UNAUTHORIZED, "凭证缺少身份信息，请重新登录");
        }
        // 往请求头里面注入可信信息
        builder.header(GatewayHeaders.USER_ID, String.valueOf(uid.longValue()))
                .header(GatewayHeaders.USER_NAME, username)
                .header(GatewayHeaders.USER_ROLE, role);
        return forwardWithSignature(builder, request.getMethod().name(), path,
                request.getURI().getRawQuery(), exchange, chain, null);
    }

    /**
     * 给请求加上一次性签名后转发（防绕过网关直连的核心）
     *
     * @param builder   已剥离伪造 header 的请求构建器（可含身份 header）
     * @param method    HTTP 方法（参与签名，防止换方法重放）
     * @param path      请求路径（参与签名，防止换路径重放）
     * @param exchange  当前交换
     * @param chain     过滤器链
     * @param unused    预留参数（保持签名简洁，当前传 null）
     * @return 转发结果
     */
    private Mono<Void> forwardWithSignature(ServerHttpRequest.Builder builder, String method, String path,
                                            String query, ServerWebExchange exchange,
                                            GatewayFilterChain chain, Void unused) {
        long timestamp = System.currentTimeMillis() / 1000;
        String nonce = UUID.randomUUID().toString();
        String signature = InternalSignature.sign(
                properties.getInternalSigning().getSecret(), method, path, query, timestamp, nonce);
        builder.header(InternalSignature.HEADER_TS, String.valueOf(timestamp))
                .header(InternalSignature.HEADER_NONCE, nonce)
                .header(InternalSignature.HEADER_SIGNATURE, signature);
        return chain.filter(exchange.mutate().request(builder.build()).build());
    }

    private boolean isPublic(String path) {
        for (String pattern : properties.getPublicPaths()) {
            if (matcher.match(pattern, path)) {
                return true;
            }
        }
        return false;
    }

    private String resolveToken(ServerHttpRequest request) {
        String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (StringUtils.hasText(header) && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return null;
    }

    /**
     * 统一加排障/安全响应头（不影响业务）
     *
     * @param exchange 当前交换
     */
    private void addCommonHeaders(ServerWebExchange exchange) {
        ServerHttpResponse response = exchange.getResponse();
        response.getHeaders().add("X-Content-Type-Options", "nosniff");
        response.getHeaders().add("X-Frame-Options", "SAMEORIGIN");
        response.getHeaders().add("Referrer-Policy", "no-referrer");
        if (!exchange.getRequest().getHeaders().containsKey("X-Request-Id")) {
            exchange.getResponse().getHeaders().add("X-Request-Id", UUID.randomUUID().toString());
        }
    }

    /**
     * 统一错误返回体：{@code {"code":401,"msg":"...","data":null}}
     * <p>与业务接口保持同一契约（前端拦截器只认这个形状）。</p>
     */
    private Mono<Void> reject(ServerWebExchange exchange, HttpStatus status, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] bytes = ("{\"code\":" + status.value() + ",\"msg\":\"" + message + "\",\"data\":null}")
                .getBytes(StandardCharsets.UTF_8);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(bytes)));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }
}
