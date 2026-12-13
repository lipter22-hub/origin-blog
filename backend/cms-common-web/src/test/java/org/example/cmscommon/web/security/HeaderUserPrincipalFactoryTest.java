package org.example.cmscommon.web.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.example.cmsadmin.common.web.GatewayHeaders;

/**
 * {@link HeaderUserPrincipalFactory} 的单元测试
 *
 * <p>重点验证"网关下发的 header → 身份对象"这条映射，以及各种残缺 header 的容错：
 * 缺字段时必须返回 null（匿名），而不是抛异常打成 500。</p>
 */
class HeaderUserPrincipalFactoryTest {

    private final HeaderUserPrincipalFactory factory = new HeaderUserPrincipalFactory();

    @Test
    @DisplayName("完整 header → 身份还原成功，权限为 ROLE_<role>")
    void fromRequest_shouldRestorePrincipal() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(GatewayHeaders.USER_ID, "42");
        request.addHeader(GatewayHeaders.USER_ROLE, "admin");
        request.addHeader(GatewayHeaders.USER_NAME, "admin");
        request.addHeader(GatewayHeaders.USER_NICKNAME, "管理员");
        request.addHeader(GatewayHeaders.USER_AVATAR, "https://example.com/a.png");
        request.addHeader(GatewayHeaders.USER_ROLE_ID, "1");

        UserPrincipal principal = factory.fromRequest(request);

        assertNotNull(principal, "关键 header 齐全时必须能还原身份");
        assertEquals(42L, principal.getId());
        assertEquals("admin", principal.getRole());
        assertEquals("admin", principal.getUsername());
        assertEquals("管理员", principal.getNickname());
        assertEquals("https://example.com/a.png", principal.getAvatar());
        assertEquals(1L, principal.getRoleId());
        // 经网关的请求没有口令
        assertNull(principal.getPassword(), "经网关的请求不应带口令");
        assertEquals(1, principal.getAuthorities().size());
        assertEquals("ROLE_admin", principal.getAuthorities().iterator().next().getAuthority());
    }

    @Test
    @DisplayName("缺少 X-User-Id → 返回 null（匿名），不抛异常")
    void fromRequest_withoutUserId_shouldBeAnonymous() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(GatewayHeaders.USER_ROLE, "admin");

        assertNull(factory.fromRequest(request));
        assertFalse(factory.hasIdentity(request));
    }

    @Test
    @DisplayName("缺少 X-User-Role → 返回 null（匿名）")
    void fromRequest_withoutRole_shouldBeAnonymous() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(GatewayHeaders.USER_ID, "42");

        assertNull(factory.fromRequest(request));
        assertFalse(factory.hasIdentity(request));
    }

    @Test
    @DisplayName("X-User-Id 不是数字 → 视为匿名，不抛 NumberFormatException")
    void fromRequest_withMalformedId_shouldBeAnonymous() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(GatewayHeaders.USER_ID, "not-a-number");
        request.addHeader(GatewayHeaders.USER_ROLE, "admin");

        assertNull(factory.fromRequest(request));
    }

    @Test
    @DisplayName("hasIdentity：关键 header 齐全才为 true")
    void hasIdentity_shouldRequireBothKeys() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(GatewayHeaders.USER_ID, "42");
        request.addHeader(GatewayHeaders.USER_ROLE, "user");

        assertTrue(factory.hasIdentity(request));
    }
}
