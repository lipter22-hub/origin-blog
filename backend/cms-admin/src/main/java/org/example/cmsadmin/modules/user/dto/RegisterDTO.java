package org.example.cmsadmin.modules.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class RegisterDTO {
    @NotBlank(message = "用户名不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, message = "密码长度不能小于6位")
    private String password;

    @NotBlank(message = "邮箱不能为空")
    @Email(message = "邮箱格式不正确")
    private String email;

    @NotBlank(message = "验证码不能为空")
    private String captchaCode;

    @Size(max = 20, message = "昵称长度不能超过20位")
    private String nickname;

    @Size(max = 11, message = "手机号长度不能超过11位")
    private String phone;

    private String avatar = "https://bekish.oss-cn-hangzhou.aliyuncs.com/avatar/2026/03/29/c5b73d0a-5d00-41e8-af86-f2241a35b4cf.webp";

    private String role = "editor";

    private Integer gender;

    private LocalDate birthday;

    private Long deptId;
}
