package org.example.cmscommon.web.security;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;

/**
 * 登录身份（跨服务共用）
 *
 * <h3>为什么从 cms-admin 搬到公共模块</h3>
 * <p>
 * 引入网关之后，主站不再解析 JWT（那是网关的事），而是从网关下发的
 * {@code X-User-Id} / {@code X-User-Role} 还原出这个对象。所有服务都需要<b>同一种</b>身份载体，
 * 否则每个服务各写一份 {@code UserPrincipal}，Controller 里的 {@code principal.getId()} 就会五花八门。
 * </p>
 *
 * <h3>为什么去掉了原来的 {@code create(User, authorities)}</h3>
 * <p>
 * 那个静态工厂 import 了业务实体 {@code modules.user.entity.User} —— 公共模块一旦依赖业务实体，
 * 就会变成"第二个单体"。实体到身份的映射留在各服务自己的 {@code UserDetailsService} 里。
 * </p>
 *
 * <h3>字段说明</h3>
 * <ul>
 *   <li>{@code id} / {@code username} / {@code role}：网关下发，业务代码最常用</li>
 *   <li>{@code avatar} / {@code nickname}：可选，网关不带时为 null，由各服务按需查库补全</li>
 *   <li>{@code password}：经过网关的请求<b>永远为 null</b>（只有服务内登录流程才会用到）</li>
 *   <li>{@code authorities}：网关只传角色，所以通常只有 {@code ROLE_xxx}</li>
 * </ul>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserPrincipal implements UserDetails {

    /** 用户 ID（X-User-Id） */
    private Long id;

    /** 登录名（X-User-Name） */
    private String username;

    /** 口令：经网关的请求恒为 null */
    private String password;

    /** 角色编码，如 admin / user（X-User-Role） */
    private String role;

    /** 头像 URL（X-User-Avatar，可空） */
    private String avatar;

    /** 昵称（X-User-Nickname，可空） */
    private String nickname;

    /** 角色 ID（X-User-Role-Id，可空） */
    private Long roleId;

    /** 权限集合（网关场景下通常只有 ROLE_xxx） */
    private Collection<? extends GrantedAuthority> authorities;

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
