package org.example.cmscommon.web.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.web.InternalSignature;
import org.example.cmsadmin.common.web.NonceStore;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;

/**
 * 内部请求签名校验过滤器（Step 0.5，替换静态 {@code X-Internal-Token}）
 *
 * <h3>要解决的问题</h3>
 * <p>
 * "JWT 只在网关校验、下游信任 header"这个方案有一个致命前提：<b>服务端口不可被绕过</b>。
 * 静态令牌一旦泄露（日志/镜像/聊天记录）就永久有效，任何人直连服务端口、带上令牌和
 * 伪造的 {@code X-User-Role: admin} 就能提权。
 * </p>
 * <p>
 * 本过滤器要求每个请求携带网关生成的<b>一次性签名</b>：
 * </p>
 * <pre>
 *   X-Internal-Ts / X-Internal-Nonce / X-Internal-Signature
 * </pre>
 *
 * <h3>三道校验的顺序（先便宜后昂贵）</h3>
 * <ol>
 *   <li>header 是否齐全（最便宜）</li>
 *   <li>时间窗（算术比较）</li>
 *   <li>nonce 一次性（一次 Redis SETNX）</li>
 *   <li>HMAC 签名（常量时间比较）</li>
 * </ol>
 * <p>先查 nonce 再验签名，可以让"重放"少一次 HMAC 计算；顺序不影响安全性。</p>
 *
 * <h3>fail-safe</h3>
 * <p>密钥为空时构造直接抛异常 → 服务启动失败。宁可起不来，也不要"看起来有签名校验、实际谁都能进"。</p>
 */
@Slf4j
public class InternalSignatureFilter extends OncePerRequestFilter {

    /** 允许不做签名校验的路径（健康检查 / 指标 / 错误页） */
    private static final String[] DEFAULT_WHITELIST = {"/actuator/**", "/error"};

    /** nonce 占用有效期：要比时间窗长，保证"窗口内不能重复" */
    private static final Duration NONCE_TTL = Duration.ofSeconds(120);

    private final String secret;
    private final long clockSkewSeconds;
    private final String[] whitelist;
    private final NonceStore nonceStore;
    private final AntPathMatcher matcher = new AntPathMatcher();

    /**
     * @param secret           共享密钥（必须非空，否则构造失败）
     * @param clockSkewSeconds 允许的时钟偏差（秒）
     * @param whitelist        允许跳过签名校验的路径（Ant 风格）
     * @param nonceStore       nonce 存储（Redis / 内存）
     */
    public InternalSignatureFilter(String secret, long clockSkewSeconds,
                                   String[] whitelist, NonceStore nonceStore) {
        if (!StringUtils.hasText(secret)) {
            throw new IllegalArgumentException(
                    "cms.security.internal-signing.secret 不能为空：空密钥等于不设防，拒绝启动");
        }
        // 密钥强度下限：文档要求 ≥32 字节随机串；短密钥会显著降低 HMAC 强度（S3 审查项）
        if (secret.length() < 32) {
            throw new IllegalArgumentException(
                    "cms.security.internal-signing.secret 太短（至少 32 字符）：请使用 ≥32 字节随机串");
        }
        this.secret = secret;
        this.clockSkewSeconds = clockSkewSeconds;
        this.whitelist = (whitelist == null || whitelist.length == 0) ? DEFAULT_WHITELIST : whitelist;
        this.nonceStore = nonceStore;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();

        if (isWhitelisted(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        String timestampHeader = request.getHeader(InternalSignature.HEADER_TS);
        String nonce = request.getHeader(InternalSignature.HEADER_NONCE);
        String signature = request.getHeader(InternalSignature.HEADER_SIGNATURE);

        if (!StringUtils.hasText(timestampHeader) || !StringUtils.hasText(nonce)
                || !StringUtils.hasText(signature)) {
            reject(request, response, "请求签名缺失（请通过网关访问）");
            return;
        }

        long timestamp;
        try {
            timestamp = Long.parseLong(timestampHeader);
        } catch (NumberFormatException e) {
            reject(request, response, "请求签名时间格式非法");
            return;
        }

        long now = System.currentTimeMillis() / 1000;
        if (!InternalSignature.isFresh(timestamp, now, clockSkewSeconds)) {
            reject(request, response, "请求签名已过期，请重试");
            return;
        }

        if (!nonceStore.tryUse(nonce, NONCE_TTL)) {
            reject(request, response, "请求签名已使用过（疑似重放）");
            return;
        }

        String query = request.getQueryString();
        if (!InternalSignature.verify(secret, request.getMethod(), path, query, timestamp, nonce, signature)) {
            reject(request, response, "请求签名无效（请通过网关访问）");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean isWhitelisted(String path) {
        for (String pattern : whitelist) {
            if (matcher.match(pattern, path)) {
                return true;
            }
        }
        return false;
    }

    private void reject(HttpServletRequest request, HttpServletResponse response, String message)
            throws IOException {
        log.warn("拒绝内部请求（疑似绕过网关直连）: {} {} —— {}", request.getMethod(),
                request.getRequestURI(), message);
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(
                "{\"code\":401,\"msg\":\"" + message + "\",\"data\":null}");
    }
}
