package org.example.cmsadmin.modules.api.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 用户端登录 DTO
 * <p>
 * username + password 为必填。captchaCode/captchaKey 为选填，
 * 仅在用户名连续登录失败 ≥3 次后，后端强制要求前端提交验证码。
 * 正常情况下（失败次数 <3）无需传验证码参数
 * </p>
 */
@Data
public class PublicLoginDTO {

    @NotBlank(message = "用户名不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    private String password;

    /** 图片验证码（选填，失败≥3次后必填） */
    private String captchaCode;

    /** 验证码唯一标识 key，从 /public/auth/captcha 响应头 captcha-key 获取（选填） */
    private String captchaKey;
}