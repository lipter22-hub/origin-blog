package org.example.cmsuser.internal.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsuser.internal.dto.AuthCredentialsDTO;
import org.example.cmsuser.internal.dto.AuthUserDTO;
import org.example.cmsuser.modules.user.dto.PublicRegisterDTO;
import org.example.cmsuser.modules.user.dto.RegisterDTO;
import org.example.cmsuser.modules.user.service.UserService;
import org.example.cmsuser.modules.user.service.emailservice.EmailService;
import org.example.cmsuser.modules.menu.mapper.MenuMapper;
import org.example.cmsuser.modules.role.entity.Role;
import org.example.cmsuser.modules.role.mapper.RoleMapper;
import org.example.cmsuser.modules.user.entity.User;
import org.example.cmsuser.modules.user.mapper.UserMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import java.util.ArrayList;
import java.util.List;

/**
 * 内部认证接口（阶段 4.4-A，仅内网 HMAC 调用，网关不路由）。
 *
 * <h3>为什么放在 user-service</h3>
 * <p>决策 D1：用户密码/角色/权限数据归 user-service，凭证校验必须跟着数据走；
 * 验证码、登录限流、JWT 签发仍留在 admin BFF（本接口只返回"认证结果"）。</p>
 */
@Slf4j
@RestController
@RequestMapping("/internal/auth")
@RequiredArgsConstructor
public class InternalAuthController {

    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final MenuMapper menuMapper;
    private final PasswordEncoder passwordEncoder;
    private final UserService userService;
    private final EmailService emailService;

    /**
     * 校验用户名密码，返回签发 token 所需的用户信息与权限
     *
     * @param credentials 用户名密码
     * @return 认证结果；失败返回业务错误（BFF 统一转成"用户名或密码错误"）
     */
    @PostMapping("/authenticate")
    public Result<AuthUserDTO> authenticate(@Validated @RequestBody AuthCredentialsDTO credentials) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, credentials.getUsername()));
        if (user == null) {
            // 不透露用户是否存在，避免账号枚举
            return Result.error("用户名或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            return Result.error("账号已被禁用");
        }
        if (!passwordEncoder.matches(credentials.getPassword(), user.getPassword())) {
            return Result.error("用户名或密码错误");
        }

        Role role = user.getRoleId() == null ? null : roleMapper.selectById(user.getRoleId());
        String roleCode = role != null ? role.getCode() : user.getRole();
        if (roleCode == null) {
            return Result.error("账号未分配角色");
        }

        List<String> authorities = new ArrayList<>();
        authorities.add("ROLE_" + roleCode);
        List<String> permissions = menuMapper.selectPermissionsByRoleId(user.getRoleId());
        if (permissions != null) {
            authorities.addAll(permissions);
        }

        AuthUserDTO dto = new AuthUserDTO();
        dto.setId(user.getId());
        dto.setUsername(user.getUsername());
        dto.setNickname(user.getNickname());
        dto.setAvatar(user.getAvatar());
        dto.setRole(roleCode);
        dto.setRoleId(user.getRoleId());
        dto.setAuthorities(authorities);
        log.info("内部认证成功: username={}, role={}", user.getUsername(), roleCode);
        return Result.success(dto);
    }

    /**
     * 发送注册邮箱验证码（内部接口；主站 BFF 只负责限流/参数校验）
     *
     * @param params 包含 email
     * @return 发送结果
     */
    @PostMapping("/send-register-code")
    public Result<String> sendRegisterCode(@RequestBody Map<String, String> params) {
        String email = params.get("email");
        if (email == null || email.isBlank()) {
            return Result.error("邮箱不能为空");
        }
        if (userService.getByEmail(email)) {
            return Result.error("邮箱已被注册");
        }
        long cooldown = emailService.checkSendLimit(email);
        if (cooldown > 0) {
            return Result.error("验证码已发送，请 " + cooldown + " 秒后再试");
        }
        emailService.sendRegisterCode(email);
        return Result.success("验证码已发送，请查收邮件");
    }

    /**
     * 发送找回密码验证码（内部接口）
     *
     * @param params 包含 email
     * @return 发送结果
     */
    @PostMapping("/send-reset-code")
    public Result<String> sendResetCode(@RequestBody Map<String, String> params) {
        String email = params.get("email");
        if (email == null || email.isBlank()) {
            return Result.error("邮箱不能为空");
        }
        if (!userService.getByEmail(email)) {
            return Result.error("该邮箱未注册");
        }
        long cooldown = emailService.checkSendLimit(email);
        if (cooldown > 0) {
            return Result.error("验证码已发送，请 " + cooldown + " 秒后再试");
        }
        emailService.sendVerificationCode(email);
        return Result.success("验证码已发送，请查收邮件");
    }

    /**
     * 管理端注册（内部接口；校验邮箱验证码）
     *
     * @param dto 注册信息
     * @return 注册结果
     */
    @PostMapping("/register/admin")
    public Result<String> registerAdmin(@Validated @RequestBody RegisterDTO dto) {
        if (!emailService.verifyCode(dto.getEmail(), dto.getCaptchaCode())) {
            return Result.error("验证码错误或已过期");
        }
        userService.register(dto);
        return Result.success("注册成功");
    }

    /**
     * 用户端公开注册（内部接口；校验邮箱验证码）
     *
     * @param dto 注册信息
     * @return 注册结果
     */
    @PostMapping("/register/public")
    public Result<String> registerPublic(@Validated @RequestBody PublicRegisterDTO dto) {
        if (!emailService.verifyCode(dto.getEmail(), dto.getCaptchaCode())) {
            return Result.error("验证码错误或已过期");
        }
        userService.registerPublicUser(dto);
        return Result.success("注册成功，请登录");
    }

    /**
     * 修改当前登录用户密码（内部接口；userId 由 BFF 从网关身份取得）
     *
     * @param userId      用户 ID
     * @param oldPassword 原密码
     * @param newPassword 新密码
     * @return 修改结果
     */
    @PostMapping("/change-password")
    public Result<Void> changePassword(@RequestParam("userId") Long userId,
                                       @RequestParam("oldPassword") String oldPassword,
                                       @RequestParam("newPassword") String newPassword) {
        userService.updatePasswordByUserId(userId, oldPassword, newPassword);
        return Result.success();
    }

    /**
     * 通过邮箱验证码重置密码（内部接口）
     *
     * @param params 包含 email / code / newPassword
     * @return 重置结果
     */
    @PostMapping("/reset-password")
    public Result<Void> resetPassword(@RequestBody Map<String, String> params) {
        String email = params.get("email");
        String code = params.get("code");
        String newPassword = params.get("newPassword");
        if (email == null || email.isBlank() || code == null || code.isBlank()
                || newPassword == null || newPassword.isBlank()) {
            return Result.error("参数不完整");
        }
        if (newPassword.length() < 4) {
            return Result.error("新密码至少4位");
        }
        if (!emailService.verifyCode(email, code)) {
            return Result.error("验证码错误或已过期");
        }
        if (!userService.updatePasswordByEmail(email, newPassword)) {
            return Result.error("用户不存在");
        }
        return Result.success();
    }
}