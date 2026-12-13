package org.example.cmsadmin.modules.auth.controller;

import com.wf.captcha.SpecCaptcha;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.modules.auth.dto.LoginRequest;
import org.example.cmsadmin.integration.user.UserDomainGateway;
import org.example.cmsadmin.modules.menu.vo.MenuTreeVO;
import org.example.cmsadmin.modules.user.dto.RegisterDTO;
import org.example.cmsadmin.integration.user.UserAuthGateway;
import org.example.cmsadmin.security.JwtTokenProvider;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final JwtTokenProvider tokenProvider;
    private final StringRedisTemplate redisTemplate;
    private final UserAuthGateway userAuthGateway;
    private final UserDomainGateway userDomainGateway;

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody LoginRequest loginRequest, HttpServletRequest request) {
        String cacheCode = redisTemplate.opsForValue().get("captcha:" + loginRequest.getCaptchaKey());
        if (cacheCode == null) {
            return Result.error("验证码已过期");
        }
        if (!cacheCode.equalsIgnoreCase(loginRequest.getCaptchaCode())) {
            return Result.error("验证码错误");
        }
        redisTemplate.delete("captcha:" + loginRequest.getCaptchaKey());

        // 阶段 4.4-A：凭证校验迁 user-service（验证码/限流/JWT 签发仍在 BFF）
        UserPrincipal userPrincipal;
        try {
            userPrincipal = userAuthGateway.authenticate(loginRequest.getUsername(), loginRequest.getPassword());
        } catch (AuthenticationException e) {
            return Result.error("用户名或密码错误");
        }

        Authentication authentication = new UsernamePasswordAuthenticationToken(
                userPrincipal, null, userPrincipal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authentication);

        String token = tokenProvider.generateToken(authentication);

        // 普通用户（role=user）不允许登录管理端
        if ("user".equals(userPrincipal.getRole())) {
            return Result.error("普通用户无权限登录管理端");
        }

        // 阶段 1.5：记录登录时间/IP 收口到用户域的语义方法，
        // 管理端登录接口不再需要知道 cms_user 有哪两列
        userDomainGateway.recordLogin(loginRequest.getUsername(), getClientIp(request));

        List<MenuTreeVO> menus = userDomainGateway.getMenuTreeByRoleId(userPrincipal.getRoleId());

        List<String> permissions = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toList());

        Map<String, Object> response = new HashMap<>();
        response.put("token", token);
        response.put("avatar", userPrincipal.getAvatar());
        response.put("nickName", userPrincipal.getNickname());
        response.put("role", userPrincipal.getRole());
        response.put("menus", menus);
        response.put("permissions", permissions);
        return Result.success(response);
    }

    // 验证码
    @GetMapping("/captcha")
    public void captcha(HttpServletResponse response) throws IOException {
        // 生成验证码
        SpecCaptcha captcha = new SpecCaptcha(130, 48, 4);
        captcha.setCharType(SpecCaptcha.TYPE_ONLY_NUMBER); // 纯数字，可根据需要修改
        String code = captcha.text().toLowerCase();
        String key = UUID.randomUUID().toString(); // 唯一标识

        // 存入 Redis，有效期 1 分钟
        redisTemplate.opsForValue().set("captcha:" + key, code, 1, TimeUnit.MINUTES);

        // 将 key 放入响应头，前端保存用于登录时提交
        response.setHeader("captcha-key", key);
        // 输出图片
        response.setContentType("image/jpeg");
        captcha.out(response.getOutputStream());
    }

    /**
     * 发送注册验证码到邮箱
     * @param params 包含 email 字段的请求体
     * @return 发送结果
     */
    @PostMapping("/send-register-code")
    public Result sendRegisterCode(@RequestBody Map<String, String> params) {
        String email = params.get("email");
        if (!StringUtils.hasText(email)) {
            return Result.error("邮箱不能为空");
        }
        return Result.success(userDomainGateway.sendRegisterCode(email));
    }

    /**
     * 注册新用户
     * @param dto 注册信息（邮箱、验证码、用户名、密码等）
     * @return 注册结果
     */
    @PostMapping("/register")
    public Result register(@Valid @RequestBody RegisterDTO dto) {
        return Result.success(userDomainGateway.registerAdmin(dto));
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
