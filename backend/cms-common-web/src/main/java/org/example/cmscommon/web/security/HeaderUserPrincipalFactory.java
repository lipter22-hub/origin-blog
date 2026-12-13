package org.example.cmscommon.web.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.example.cmsadmin.common.web.GatewayHeaders;

/**
 * 从网关下发的 header 还原登录身份（阶段 3.3 / D2）
 *
 * <h3>它在链路里的位置</h3>
 * <pre>
 *   浏览器 --JWT--> 网关（唯一持有 jwt.secret，校验并解析）
 *                      │ 注入 X-User-Id / X-User-Role / X-Internal-Token
 *                      ▼
 *                   下游服务：本工厂用 header 造 UserPrincipal
 *                      → 放进 SecurityContext → Controller 里照旧 principal.getId()
 * </pre>
 *
 * <h3>为什么下游不自己解析 JWT</h3>
 * <p>
 * 只有一个进程持有密钥，密钥轮换只影响网关；下游被绕过直接访问时拿不到合法 JWT，
 * 也拿不到内部令牌，从而被 {@link InternalTokenFilter} 拦住。
 * </p>
 *
 * <h3>权限怎么来</h3>
 * <p>
 * 网关只传角色（{@code X-User-Role}），所以这里生成 {@code ROLE_<role>} 一条 authority，
 * 与现有 {@code @PreAuthorize("hasRole('admin')")}、{@code "admin".equals(principal.getRole())}
 * 的用法完全兼容。菜单级 permission 不经过 header（太长），需要时由服务自己查。
 * </p>
 */
public class HeaderUserPrincipalFactory {

    /**
     * 用请求 header 构造身份
     *
     * @param request 当前请求
     * @return 身份对象；缺少 {@code X-User-Id} 或 {@code X-User-Role} 时返回 {@code null}
     *         （表示"匿名/未登录"，与现有鉴权逻辑的 null 语义一致）
     */
    public UserPrincipal fromRequest(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        Long id = parseLong(request.getHeader(GatewayHeaders.USER_ID));
        String role = trimToNull(request.getHeader(GatewayHeaders.USER_ROLE));
        if (id == null || role == null) {
            return null;
        }

        String username = trimToNull(request.getHeader(GatewayHeaders.USER_NAME));
        String nickname = trimToNull(request.getHeader(GatewayHeaders.USER_NICKNAME));
        String avatar = trimToNull(request.getHeader(GatewayHeaders.USER_AVATAR));
        Long roleId = parseLong(request.getHeader(GatewayHeaders.USER_ROLE_ID));

        List<GrantedAuthority> authorities = new ArrayList<>(1);
        authorities.add(new SimpleGrantedAuthority("ROLE_" + role));

        // 经网关的请求没有口令（password 恒为 null）
        return new UserPrincipal(id, username, null, role, avatar, nickname, roleId,
                Collections.unmodifiableList(authorities));
    }

    /**
     * 请求是否携带身份（只判断关键 header，不做数据库校验）
     *
     * @param request 当前请求
     * @return true 表示网关已经下发了身份
     */
    public boolean hasIdentity(HttpServletRequest request) {
        return request != null
                && parseLong(request.getHeader(GatewayHeaders.USER_ID)) != null
                && StringUtils.hasText(request.getHeader(GatewayHeaders.USER_ROLE));
    }

    private static Long parseLong(String value) {
        String v = trimToNull(value);
        if (v == null) {
            return null;
        }
        try {
            return Long.valueOf(v);
        } catch (NumberFormatException e) {
            // 非法 header 视为"没有身份"，不要抛异常把请求打成 500
            return null;
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        return v.isEmpty() ? null : v;
    }
}
