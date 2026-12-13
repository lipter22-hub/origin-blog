package org.example.cmsadmin.modules.api.controller;

import com.wf.captcha.SpecCaptcha;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.annotation.RateLimit;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.modules.api.dto.PublicLoginDTO;
import org.example.cmsadmin.integration.user.UserAuthGateway;
import org.example.cmsadmin.integration.user.UserDomainGateway;
import org.example.cmsadmin.modules.user.dto.PublicRegisterDTO;
import org.example.cmsadmin.security.JwtTokenProvider;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 用户端认证公开 API
 * <p>
 * 提供用户端登录、注册、发送验证码等接口，复用 cms_user 表账号体系。
 * 注册需先通过邮箱获取验证码，登录含门槛式验证码 + IP 锁定安全机制
 * </p>
 *
 * <h3>登录安全机制</h3>
 * <ul>
 *   <li><b>IP 黑名单</b>：同一 IP 累计失败 20 次 → Redis 封禁 15 分钟</li>
 *   <li><b>门槛式验证码</b>：同一用户名连续失败 3 次 → 必须输入图片验证码</li>
 *   <li><b>Redis 计数器</b>：login_attempts:{username}（失败+1/成功删除，TTL 15 分钟）</li>
 *   <li><b>登录成功</b>：清除用户名失败计数 + IP 失败计数，记录登录时间+IP</li>
 * </ul>
 */
@RestController
@RequestMapping("/public/auth")
@RequiredArgsConstructor
public class PublicAuthController {

    /** Redis Key 前缀：用户名登录失败计数 */
    private static final String LOGIN_ATTEMPTS_PREFIX = "login_attempts:";
    /** Redis Key 前缀：IP 登录失败计数 */
    private static final String IP_ATTEMPTS_PREFIX = "login_ip_attempts:";
    /** Redis Key 前缀：IP 黑名单（封禁 IP） */
    private static final String IP_BLACK_PREFIX = "login_ip_black:";
    /** Redis Key 前缀：图片验证码 */
    private static final String CAPTCHA_PREFIX = "captcha:";
    /** 触发门槛验证码的失败次数阈值 */
    private static final int CAPTCHA_THRESHOLD = 3;
    /** IP 累计失败次数封禁阈值 */
    private static final int IP_LOCK_THRESHOLD = 20;
    /** 计数器/黑名单 TTL（分钟） */
    private static final int COUNTER_TTL_MINUTES = 15;
    /** 图片验证码 TTL（分钟） */
    private static final int CAPTCHA_TTL_MINUTES = 1;

    private final UserAuthGateway userAuthGateway;
    private final JwtTokenProvider tokenProvider;
    private final UserDomainGateway userDomainGateway;
    private final StringRedisTemplate redisTemplate;

    /**
     * 用户端登录（含门槛式验证码 + IP 锁定）
     * <p>
     * 流程：
     * <ol>
     *   <li>检查 IP 是否在黑名单中（是则拒绝）</li>
     *   <li>查询用户名累计失败次数，≥3 次则校验图片验证码</li>
     *   <li>Spring Security 认证</li>
     *   <li>成功：清除所有计数器，返回 JWT Token</li>
     *   <li>失败：递增计数，IP 失败≥20 次则封禁</li>
     * </ol>
     * </p>
     *
     * @param loginDTO 登录请求体（username、password 必填；captchaCode、captchaKey 选填）
     * @param request  HTTP 请求（用于获取客户端 IP）
     * @return 登录成功返回 JWT Token + 用户信息
     */
    @PostMapping("/login")
    @RateLimit(capacity = 5, refillRate = 5, refillPeriod = 60)
    public Result<Map<String, Object>> login(@Valid @RequestBody PublicLoginDTO loginDTO,
                                              HttpServletRequest request) {
        String username = loginDTO.getUsername();
        String clientIp = getClientIp(request);

        // ========== 1. IP 黑名单检查 ==========
        String ipBlackKey = IP_BLACK_PREFIX + clientIp;
        if (Boolean.TRUE.equals(redisTemplate.hasKey(ipBlackKey))) {
            Long remaining = redisTemplate.getExpire(ipBlackKey, TimeUnit.SECONDS);
            long minutes = (remaining != null && remaining > 0) ? remaining / 60 + 1 : 15;
            return Result.error("IP 已被临时封禁，请 " + minutes + " 分钟后重试");
        }

        // ========== 2. 门槛式验证码检查 ==========
        String attemptsKey = LOGIN_ATTEMPTS_PREFIX + username;
        String attemptsStr = redisTemplate.opsForValue().get(attemptsKey);
        int currentAttempts = attemptsStr != null ? Integer.parseInt(attemptsStr) : 0;

        if (currentAttempts >= CAPTCHA_THRESHOLD) {
            // 需要验证码
            if (!StringUtils.hasText(loginDTO.getCaptchaKey()) || !StringUtils.hasText(loginDTO.getCaptchaCode())) {
                return Result.error("登录失败次数过多，请输入验证码");
            }
            String cachedCode = redisTemplate.opsForValue().get(CAPTCHA_PREFIX + loginDTO.getCaptchaKey());
            if (cachedCode == null) {
                return Result.error("验证码已过期，请刷新后重试");
            }
            if (!cachedCode.equalsIgnoreCase(loginDTO.getCaptchaCode())) {
                return Result.error("验证码错误");
            }
            // 验证码使用后删除，防止重复利用
            redisTemplate.delete(CAPTCHA_PREFIX + loginDTO.getCaptchaKey());
        }

        // ========== 3. Spring Security 认证 ==========
        try {
            // 阶段 4.4-A：凭证校验迁 user-service；验证码/限流/JWT 签发仍在 BFF
            UserPrincipal userPrincipal = userAuthGateway.authenticate(username, loginDTO.getPassword());
            Authentication authentication = new UsernamePasswordAuthenticationToken(
                    userPrincipal, null, userPrincipal.getAuthorities());

            // ===== 认证成功：清除计数器 =====
            redisTemplate.delete(attemptsKey);
            redisTemplate.delete(IP_ATTEMPTS_PREFIX + clientIp);

            // 记录登录时间和 IP（阶段 1.5：收口到用户域的语义方法，
            // 登录接口不再需要知道 cms_user 有 last_login_time / last_login_ip 两列）
            userDomainGateway.recordLogin(username, clientIp);

            // 生成 JWT Token
            String token = tokenProvider.generateToken(authentication);

            // 构建响应
            Map<String, Object> response = new HashMap<>();
            response.put("token", token);
            response.put("userId", userPrincipal.getId());
            response.put("nickname", userPrincipal.getNickname());
            response.put("avatar", userPrincipal.getAvatar());
            response.put("role", userPrincipal.getRole());
            return Result.success(response);

        } catch (BadCredentialsException e) {
            // 密码错误不透露具体原因，统一返回"用户名或密码错误"
            // BadCredentialsException 是 AuthenticationException 的子类，在父类 catch 之前先精确匹配后 fallthrough
        } catch (AuthenticationException e) {
            // 用户名不存在等其他认证异常
        }

        // ========== 4. 认证失败：递增计数器 ==========
        int newAttempts = currentAttempts + 1;
        redisTemplate.opsForValue().set(attemptsKey, String.valueOf(newAttempts),
                Duration.ofMinutes(COUNTER_TTL_MINUTES));

        // IP 失败计数递增
        String ipAttemptsKey = IP_ATTEMPTS_PREFIX + clientIp;
        String ipAttemptsStr = redisTemplate.opsForValue().get(ipAttemptsKey);
        int ipAttempts = ipAttemptsStr != null ? Integer.parseInt(ipAttemptsStr) : 0;
        ipAttempts++;
        redisTemplate.opsForValue().set(ipAttemptsKey, String.valueOf(ipAttempts),
                Duration.ofMinutes(COUNTER_TTL_MINUTES));

        // IP 累计失败 ≥20 次 → 加入黑名单 15 分钟
        if (ipAttempts >= IP_LOCK_THRESHOLD) {
            redisTemplate.opsForValue().set(ipBlackKey, "1", Duration.ofMinutes(COUNTER_TTL_MINUTES));
            return Result.error("账号或密码输入错误次数太多，请 15 分钟后重试");
        }

        // 返回统一错误信息，不透露剩余次数（安全考虑）
        return Result.error("用户名或密码错误");
    }

    /**
     * 生成图片验证码
     * <p>
     * 生成 4 位纯数字验证码图片，key 通过响应头 captcha-key 返回，
     * 前端需保存 key 并在登录时提交。验证码 1 分钟有效期
     * </p>
     *
     * @param response HTTP 响应（用于输出图片）
     */
    @GetMapping("/captcha")
    public void captcha(HttpServletResponse response) throws IOException {
        // 生成 4 位纯数字验证码
        SpecCaptcha captcha = new SpecCaptcha(130, 48, 4);
        captcha.setCharType(SpecCaptcha.TYPE_ONLY_NUMBER);
        String code = captcha.text().toLowerCase();
        String key = UUID.randomUUID().toString();

        // 存入 Redis，1 分钟有效
        redisTemplate.opsForValue().set(CAPTCHA_PREFIX + key, code, CAPTCHA_TTL_MINUTES, TimeUnit.MINUTES);

        // key 通过响应头返回，前端从 headers 中读取
        response.setHeader("captcha-key", key);
        // 禁用缓存，确保每次请求获取新验证码
        response.setHeader("Cache-Control", "no-store, no-cache");
        response.setContentType("image/jpeg");
        captcha.out(response.getOutputStream());
    }

    /**
     * 发送注册验证码
     * <p>
     * 限流：每分钟每个 IP 最多 1 次（防短信/邮箱轰炸）
     * </p>
     */
    @PostMapping("/send-register-code")
    @RateLimit(capacity = 1, refillRate = 1, refillPeriod = 60)
    public Result<String> sendRegisterCode(@RequestBody Map<String, String> params) {
        String email = params.get("email");
        // 校验邮箱参数
        if (!StringUtils.hasText(email)) {
            return Result.error("邮箱不能为空");
        }
        return Result.success(userDomainGateway.sendRegisterCode(email));
    }

    /**
     * 用户端公开注册（需邮箱验证码）
     * <p>
     * 注册流程：
     * <ol>
     *   <li>前端先调用 /send-register-code 获取邮箱验证码</li>
     *   <li>用户填写完整信息后提交注册，后端校验验证码</li>
     *   <li>验证码正确则创建用户，角色固定为 user（roleId=3）</li>
     * </ol>
     * </p>
     *
     * @param dto 注册信息（username、password、email、captchaCode 必填，其余选填）
     * @return 注册成功提示
     */
    @PostMapping("/register")
    @RateLimit(capacity = 3, refillRate = 1, refillPeriod = 60)
    public Result<String> register(@Valid @RequestBody PublicRegisterDTO dto) {
        return Result.success(userDomainGateway.registerPublic(dto));
    }

    /**
     * 修改当前登录用户的密码
     * <p>
     * 需提供原密码进行身份验证，新密码长度至少 4 位。
     * 密码修改成功后，前端应清除登录状态并跳转到登录页重新登录。
     * </p>
     *
     * @param body 包含 oldPassword、newPassword 的请求体
     * @return 修改结果
     */
    @PutMapping("/change-password")
    @RateLimit(capacity = 5, refillRate = 3, refillPeriod = 60)
    public Result<Void> changePassword(@RequestBody Map<String, String> body) {
        String oldPassword = body.get("oldPassword");
        String newPassword = body.get("newPassword");
        if (!StringUtils.hasText(oldPassword)) return Result.error("原密码不能为空");
        if (!StringUtils.hasText(newPassword)) return Result.error("新密码不能为空");
        if (newPassword.length() < 4) return Result.error("新密码至少4位");
        userDomainGateway.changePassword(oldPassword, newPassword);
        return Result.success(null);
    }

    /**
     * 发送重置密码验证码到邮箱
     * <p>
     * 用于忘记密码场景，向已注册邮箱发送 6 位验证码，5 分钟有效。
     * 限流：每分钟每个 IP 最多 1 次。
     * </p>
     *
     * @param params 包含 email 的请求体
     * @return 发送结果
     */
    @PostMapping("/send-reset-code")
    @RateLimit(capacity = 1, refillRate = 1, refillPeriod = 60)
    public Result<Void> sendResetCode(@RequestBody Map<String, String> params) {
        String email = params.get("email");
        if (!StringUtils.hasText(email)) return Result.error("邮箱不能为空");
        userDomainGateway.sendResetCode(email);
        return Result.success(null);
    }

    /**
     * 通过邮箱验证码重置密码（忘记密码流程）
     * <p>
     * 需先调用 /send-reset-code 获取邮箱验证码。
     * 验证通过后使用 BCrypt 加密新密码并更新。
     * </p>
     *
     * @param params 包含 email、code、newPassword 的请求体
     * @return 重置结果
     */
    @PostMapping("/reset-password")
    @RateLimit(capacity = 3, refillRate = 3, refillPeriod = 60)
    public Result<Void> resetPassword(@RequestBody Map<String, String> params) {
        String email = params.get("email");
        String code = params.get("code");
        String newPassword = params.get("newPassword");
        if (!StringUtils.hasText(email) || !StringUtils.hasText(code) || !StringUtils.hasText(newPassword)) {
            return Result.error("参数不完整");
        }
        if (newPassword.length() < 4) return Result.error("新密码至少4位");
        userDomainGateway.resetPassword(email, code, newPassword);
        return Result.success(null);
    }

    /**
     * 获取客户端真实 IP
     * <p>
     * 依次从 X-Forwarded-For → Proxy-Client-IP → WL-Proxy-Client-IP → getRemoteAddr() 获取，
     * 兼容 Nginx 反向代理和多层代理场景
     * </p>
     *
     * @param request HTTP 请求
     * @return 客户端 IP 地址
     */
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
        // 多级代理时取第一个 IP（客户端真实 IP）
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
