package org.example.cmsadmin.integration.user;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 用户域内部认证结果（阶段 4.4-A，admin 侧 DTO）。
 *
 * <p>字段与 user-service 的 {@code org.example.cmsuser.internal.dto.AuthUserDTO} 对齐；
 * BFF 用它构造 {@code UserPrincipal} 并签发 JWT。</p>
 */
@Data
public class AuthUserDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户 ID */
    private Long id;

    /** 用户名 */
    private String username;

    /** 昵称 */
    private String nickname;

    /** 头像 */
    private String avatar;

    /** 角色编码（admin / user） */
    private String role;

    /** 角色 ID */
    private Long roleId;

    /** 权限串（ROLE_admin、article:delete 等） */
    private List<String> authorities;
}
