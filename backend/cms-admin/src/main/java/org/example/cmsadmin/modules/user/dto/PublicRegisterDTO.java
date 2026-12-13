package org.example.cmsadmin.modules.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

/**
 * 用户端公开注册 DTO
 * <p>
 * 邮箱 + 验证码为必填，注册后角色自动设为 user（roleId=3），仅可登录用户端。
 * 相比旧版增加了 phone、gender、birthday、remark、avatar 等可选字段，
 * 让用户注册时能一次性填写更多个人资料
 * </p>
 */
@Data
public class PublicRegisterDTO {

    /** 用户名（必填，登录用） */
    @NotBlank(message = "用户名不能为空")
    @Size(min = 2, max = 50, message = "用户名长度需在 2~50 位之间")
    private String username;

    /** 密码（必填，BCrypt 加密存储） */
    @NotBlank(message = "密码不能为空")
    @Size(min = 4, max = 100, message = "密码长度需在 4~100 位之间")
    private String password;

    /** 邮箱（必填，用于接收验证码和后续通知） */
    @NotBlank(message = "邮箱不能为空")
    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱长度不能超过 100 位")
    private String email;

    /** 邮箱验证码（必填，调用 send-register-code 获取） */
    @NotBlank(message = "验证码不能为空")
    private String captchaCode;

    /** 昵称（选填，不填则默认用用户名） */
    @Size(max = 50, message = "昵称长度不能超过 50 位")
    private String nickname;

    /** 手机号（选填） */
    @Size(max = 20, message = "手机号长度不能超过 20 位")
    private String phone;

    /** 性别：0-未知，1-男，2-女（选填，默认 0） */
    private Integer gender;

    /** 生日（选填） */
    private LocalDate birthday;

    /** 个性签名/备注（选填） */
    @Size(max = 500, message = "备注长度不能超过 500 位")
    private String remark;

    /** 头像 URL（选填，不填则使用默认头像） */
    private String avatar;
}