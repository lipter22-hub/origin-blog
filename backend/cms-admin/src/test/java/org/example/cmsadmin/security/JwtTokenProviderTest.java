package org.example.cmsadmin.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.example.cmscommon.web.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link JwtTokenProvider} 的 claim 契约测试（阶段 3.3）
 *
 * <h3>为什么需要这个测试</h3>
 * <p>
 * 网关以后<b>只从 token 里</b>取 {@code uid} / {@code role} 来注入下游 header。
 * 如果签发端哪天漏了这两个 claim，症状是"登录成功但下游拿不到用户"——
 * 排查成本很高（日志里只有 401/空身份）。这条测试把契约钉死。
 * </p>
 *
 * <h3>为什么用反射注入字段</h3>
 * <p>
 * {@code JwtTokenProvider} 通过 {@code @Value} 取密钥，不是 Spring 上下文里就构造不出来；
 * 用 {@link ReflectionTestUtils} 直接塞值，避免为了一个纯函数测试启动整个容器。
 * </p>
 */
class JwtTokenProviderTest {

    /** 测试密钥：HS256 要求 ≥ 32 字节 */
    private static final String SECRET = "unit-test-jwt-secret-key-0123456789abcdef";
    private static final int EXPIRATION_MS = 3_600_000;

    private JwtTokenProvider provider;

    @BeforeEach
    void setUp() {
        provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "jwtSecret", SECRET);
        ReflectionTestUtils.setField(provider, "jwtExpiration", EXPIRATION_MS);
    }

    @Test
    @DisplayName("签发的 token 必须带 uid / role / authorities（网关依赖前两个）")
    void generateToken_shouldCarryUidAndRole() {
        UserPrincipal principal = new UserPrincipal(
                42L, "alice", null, "admin", null, "爱丽丝", 1L,
                List.of(new SimpleGrantedAuthority("ROLE_admin"),
                        new SimpleGrantedAuthority("article:edit")));
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());

        String token = provider.generateToken(authentication);
        assertNotNull(token);

        Claims claims = parse(token);
        assertEquals("alice", claims.getSubject(), "sub 仍是 username（兼容老逻辑）");

        // ★ 网关要用的两个字段
        assertEquals(42, ((Number) claims.get("uid")).intValue(), "uid 必须是数字型 claim");
        assertEquals("admin", claims.get("role"));

        // 权限串保留在 token 里（管理端菜单会读），但不进 header
        @SuppressWarnings("unchecked")
        List<String> authorities = (List<String>) claims.get("authorities");
        assertNotNull(authorities);
        assertTrue(authorities.contains("ROLE_admin"));
        assertTrue(authorities.contains("article:edit"));
    }

    @Test
    @DisplayName("签发后能通过 validateToken 校验（同一密钥）")
    void generatedToken_shouldBeValid() {
        UserPrincipal principal = new UserPrincipal(
                1L, "bob", null, "user", null, null, 2L,
                List.of(new SimpleGrantedAuthority("ROLE_user")));
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());

        String token = provider.generateToken(authentication);

        assertTrue(provider.validateToken(token));
        assertEquals("bob", provider.getUsernameFromToken(token));
    }

    /** 用同一密钥解析（不依赖 provider 内部实现，避免"自己验自己"的假通过） */
    private Claims parse(String token) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }
}
