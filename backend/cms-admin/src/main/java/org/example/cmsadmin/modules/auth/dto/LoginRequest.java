package org.example.cmsadmin.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LoginRequest {
    @NotBlank(message = "用户名不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    private String password;

    @NotBlank
    private String captchaCode;   // 用户输入的验证码

    @NotBlank
    private String captchaKey;    // 从响应头中获取的 key
}
