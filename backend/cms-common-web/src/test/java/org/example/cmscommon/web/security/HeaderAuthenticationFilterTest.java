package org.example.cmscommon.web.security;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import org.example.cmsadmin.common.web.GatewayHeaders;

/**
 * {@link HeaderAuthenticationFilter} 的单元测试（阶段 3.3）
 *
 * <p>重点验证三件事：header 齐全时 SecurityContext 有身份、缺 header 时保持匿名、
 * 线程复用时不会残留上一个请求的身份。</p>
 */
class HeaderAuthenticationFilterTest {

    private final HeaderAuthenticationFilter filter =
            new HeaderAuthenticationFilter(new HeaderUserPrincipalFactory());

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("header 齐全 → SecurityContext 里有 UserPrincipal，权限为 ROLE_<role>")
    void withIdentityHeaders_shouldPopulateSecurityContext() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/articles");
        request.addHeader(GatewayHeaders.USER_ID, "7");
        request.addHeader(GatewayHeaders.USER_ROLE, "admin");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(authentication, "身份必须被设置");
        assertInstanceOf(UserPrincipal.class, authentication.getPrincipal());
        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        assertEquals(7L, principal.getId());
        assertEquals("admin", principal.getRole());
        assertEquals("ROLE_admin", authentication.getAuthorities().iterator().next().getAuthority());
    }

    @Test
    @DisplayName("没有身份 header → 保持匿名（不抛异常，公开接口仍可访问）")
    void withoutIdentityHeaders_shouldStayAnonymous() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/public/articles");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertNull(SecurityContextHolder.getContext().getAuthentication(),
                "没有 header 时不能凭空造身份");
    }

    @Test
    @DisplayName("线程复用：上一个请求的身份必须被清掉（防串号）")
    void staleContext_shouldBeCleared() throws Exception {
        // 模拟上一个请求留下的身份
        UserPrincipal leaked = new UserPrincipal(999L, "leaked", null, "admin", null, null, 1L,
                java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_admin")));
        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(leaked, null, leaked.getAuthorities()));

        // 本次请求没有身份 header
        HttpServletRequest request = (HttpServletRequest) new MockHttpServletRequest("GET", "/public/articles");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertNull(SecurityContextHolder.getContext().getAuthentication(),
                "残留身份必须被清理，否则会串号");
    }
}
