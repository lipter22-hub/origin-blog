package org.example.cmsadmin.integration.user;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 用户域内部认证请求（阶段 4.4-A，admin 侧 DTO）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthCredentialsDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户名 */
    private String username;

    /** 明文密码（仅在内网签名通道内传输，不落日志） */
    private String password;
}
