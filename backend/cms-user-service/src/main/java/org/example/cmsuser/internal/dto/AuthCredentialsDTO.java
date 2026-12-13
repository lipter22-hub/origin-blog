package org.example.cmsuser.internal.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 内部认证请求（阶段 4.4-A）。
 *
 * <p>admin BFF 校验完验证码/限流后，把用户名密码转发给 user-service 做凭证校验。</p>
 */
@Data
public class AuthCredentialsDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户名 */
    @NotBlank(message = "用户名不能为空")
    private String username;

    /** 明文密码（走内网 HMAC 通道，不记日志） */
    @NotBlank(message = "密码不能为空")
    private String password;
}
