package org.example.cmsuser.internal.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 内部认证结果（阶段 4.4-A）。
 *
 * <p>由 user-service 返回给 admin BFF；BFF 用它构造 {@code UserPrincipal} 并签发 JWT。
 * 这里**只带签发 token 与返回前端所需字段**，不返回密码等敏感信息。</p>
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

    /** 角色编码（如 admin / user） */
    private String role;

    /** 角色 ID */
    private Long roleId;

    /** 权限串（ROLE_admin、article:delete 等，供 BFF 签发 token 与管理端菜单使用） */
    private List<String> authorities;
}
