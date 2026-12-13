package org.example.cmsadmin.integration.user;

import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.modules.menu.vo.MenuTreeVO;
import org.example.cmsadmin.modules.user.dto.PublicRegisterDTO;
import org.example.cmsadmin.modules.user.dto.RegisterDTO;
import org.example.cmsadmin.modules.user.dto.UserBriefDTO;
import org.example.cmsadmin.modules.user.dto.UserProfileDTO;
import org.example.cmsadmin.modules.user.dto.UserProfileUpdateDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

/**
 * 用户域内部接口 Feign 客户端（阶段 4.4）。
 *
 * <p>覆盖 BFF 需要的用户/认证/菜单/日志/访问日志能力；路径全部写在方法注解上
 * （不要用 {@code @FeignClient(path=...)}，会破坏自动签名，见 CLAUDE 规则 52）。</p>
 */
@FeignClient(name = "cms-user-service", contextId = "userServiceClient")
public interface UserServiceClient {

    // ==================== 认证 ====================

    /**
     * 校验用户名密码
     *
     * @param credentials 用户名密码
     * @return 认证结果（失败时 data 为 null）
     */
    @PostMapping("/internal/auth/authenticate")
    Result<AuthUserDTO> authenticate(@RequestBody AuthCredentialsDTO credentials);

    /**
     * 发送注册验证码
     *
     * @param body 包含 email
     * @return 提示信息
     */
    @PostMapping("/internal/auth/send-register-code")
    Result<String> sendRegisterCode(@RequestBody Map<String, String> body);

    /**
     * 发送找回密码验证码
     *
     * @param body 包含 email
     * @return 提示信息
     */
    @PostMapping("/internal/auth/send-reset-code")
    Result<String> sendResetCode(@RequestBody Map<String, String> body);

    /**
     * 管理端注册（校验邮箱验证码）
     *
     * @param dto 注册信息
     * @return 提示信息
     */
    @PostMapping("/internal/auth/register/admin")
    Result<String> registerAdmin(@RequestBody RegisterDTO dto);

    /**
     * 用户端公开注册（校验邮箱验证码）
     *
     * @param dto 注册信息
     * @return 提示信息
     */
    @PostMapping("/internal/auth/register/public")
    Result<String> registerPublic(@RequestBody PublicRegisterDTO dto);

    /**
     * 修改当前登录用户密码
     *
     * @param userId      用户 ID
     * @param oldPassword 原密码
     * @param newPassword 新密码
     * @return 成功结果
     */
    @PostMapping("/internal/auth/change-password")
    Result<Void> changePassword(@RequestParam("userId") Long userId,
                                @RequestParam("oldPassword") String oldPassword,
                                @RequestParam("newPassword") String newPassword);

    /**
     * 通过邮箱验证码重置密码
     *
     * @param body 包含 email / code / newPassword
     * @return 成功结果
     */
    @PostMapping("/internal/auth/reset-password")
    Result<Void> resetPassword(@RequestBody Map<String, String> body);

    // ==================== 用户 ====================

    /**
     * 全站用户总数（仪表盘）
     *
     * @return 用户数
     */
    @GetMapping("/internal/user/count")
    Result<Long> countUsers();

    /**
     * 公开用户主页资料
     *
     * @param id 用户 ID
     * @return 用户资料
     */
    @GetMapping("/internal/user/profile/{id}")
    Result<UserProfileDTO> getPublicProfile(@PathVariable("id") Long id);

    /**
     * 更新当前登录用户资料（userId 由 BFF 从网关身份取得）
     *
     * @param userId    用户 ID
     * @param updateDto 可更新字段
     * @return 成功结果
     */
    @PutMapping("/internal/user/profile")
    Result<Void> updateProfile(@RequestParam("userId") Long userId,
                               @RequestBody UserProfileUpdateDto updateDto);

    /**
     * 用户精简信息
     *
     * @param id 用户 ID
     * @return 精简信息
     */
    @GetMapping("/internal/user/brief/{id}")
    Result<UserBriefDTO> getBrief(@PathVariable("id") Long id);

    /**
     * 批量用户精简信息
     *
     * @param ids 逗号分隔的用户 ID
     * @return 精简信息列表
     */
    @GetMapping("/internal/user/briefs")
    Result<List<UserBriefDTO>> getBriefs(@RequestParam("ids") String ids);

    /**
     * 记录登录时间/IP
     *
     * @param username 用户名
     * @param ip       客户端 IP
     * @return 成功结果
     */
    @PostMapping("/internal/user/record-login")
    Result<Void> recordLogin(@RequestParam("username") String username,
                             @RequestParam(value = "ip", required = false) String ip);

    // ==================== 菜单 ====================

    /**
     * 按角色取菜单树（管理端登录/动态路由）
     *
     * @param roleId 角色 ID
     * @return 菜单树
     */
    @GetMapping("/internal/menu/tree-by-role/{roleId}")
    Result<List<MenuTreeVO>> getMenuTreeByRoleId(@PathVariable("roleId") Long roleId);

    // ==================== 日志/访问日志 ====================


    /**
     * 记录文章访问（PV/UV）
     *
     * @param articleId 文章 ID
     * @param userId    登录用户 ID（匿名 null）
     * @param pageUrl   页面 URL
     * @param ip        客户端 IP
     * @param referer   来源页
     * @param userAgent User-Agent
     * @return 成功结果
     */
    @PostMapping("/internal/access-log/article")
    Result<Void> saveArticleAccess(@RequestParam("articleId") Long articleId,
                                   @RequestParam(value = "userId", required = false) Long userId,
                                   @RequestParam(value = "pageUrl", required = false) String pageUrl,
                                   @RequestParam(value = "ip", required = false) String ip,
                                   @RequestParam(value = "referer", required = false) String referer,
                                   @RequestParam(value = "userAgent", required = false) String userAgent);
}
