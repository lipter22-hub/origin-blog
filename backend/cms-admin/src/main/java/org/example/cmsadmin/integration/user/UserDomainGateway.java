package org.example.cmsadmin.integration.user;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.modules.menu.vo.MenuTreeVO;
import org.example.cmsadmin.modules.user.dto.PublicRegisterDTO;
import org.example.cmsadmin.modules.user.dto.RegisterDTO;
import org.example.cmsadmin.modules.user.dto.UserBriefDTO;
import org.example.cmsadmin.modules.user.dto.UserProfileDTO;
import org.example.cmsadmin.modules.user.dto.UserProfileUpdateDto;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 用户域网关（阶段 4.4）：把 user-service 内部接口的 {@link Result} 解包成本地类型。
 *
 * <p>统一处理失败：服务端返回业务错误时抛 {@link BusinessException}，
 * 让 BFF 的异常处理链保持原有行为。</p>
 */
@Component
@RequiredArgsConstructor
public class UserDomainGateway {

    private final UserServiceClient userServiceClient;

    // ==================== 认证 ====================

    /**
     * 发送注册验证码
     *
     * @param email 邮箱
     * @return 提示信息
     */
    public String sendRegisterCode(String email) {
        return unwrapMessage(userServiceClient.sendRegisterCode(Map.of("email", email)), "发送验证码失败");
    }

    /**
     * 发送找回密码验证码
     *
     * @param email 邮箱
     * @return 提示信息
     */
    public String sendResetCode(String email) {
        return unwrapMessage(userServiceClient.sendResetCode(Map.of("email", email)), "发送验证码失败");
    }

    /**
     * 管理端注册
     *
     * @param dto 注册信息
     * @return 提示信息
     */
    public String registerAdmin(RegisterDTO dto) {
        return unwrapMessage(userServiceClient.registerAdmin(dto), "注册失败");
    }

    /**
     * 用户端公开注册
     *
     * @param dto 注册信息
     * @return 提示信息
     */
    public String registerPublic(PublicRegisterDTO dto) {
        return unwrapMessage(userServiceClient.registerPublic(dto), "注册失败");
    }

    /**
     * 修改当前登录用户密码
     *
     * @param oldPassword 原密码
     * @param newPassword 新密码
     */
    public void changePassword(String oldPassword, String newPassword) {
        Long userId = currentUserId();
        if (userId == null) {
            throw new BusinessException("未登录");
        }
        unwrapVoid(userServiceClient.changePassword(userId, oldPassword, newPassword), "修改密码失败");
    }

    /**
     * 通过邮箱验证码重置密码
     *
     * @param email       邮箱
     * @param code        验证码
     * @param newPassword 新密码
     */
    public void resetPassword(String email, String code, String newPassword) {
        unwrapVoid(userServiceClient.resetPassword(
                Map.of("email", email, "code", code, "newPassword", newPassword)), "重置密码失败");
    }

    /**
     * 记录登录时间/IP
     *
     * @param username 用户名
     * @param ip       客户端 IP
     */
    public void recordLogin(String username, String ip) {
        unwrapVoid(userServiceClient.recordLogin(username, ip), "记录登录信息失败");
    }

    // ==================== 用户 ====================

    /**
     * 全站用户总数
     *
     * @return 用户数
     */
    public long countUsers() {
        return unwrap(userServiceClient.countUsers(), "查询用户总数失败");
    }

    /**
     * 公开用户主页资料
     *
     * @param userId 用户 ID
     * @return 用户资料
     */
    public UserProfileDTO getPublicProfile(Long userId) {
        return unwrap(userServiceClient.getPublicProfile(userId), "查询用户资料失败");
    }

    /**
     * 按角色取菜单树
     *
     * @param roleId 角色 ID
     * @return 菜单树
     */
    public List<MenuTreeVO> getMenuTreeByRoleId(Long roleId) {
        return unwrap(userServiceClient.getMenuTreeByRoleId(roleId), "查询菜单失败");
    }

    /**
     * 更新当前登录用户资料（userId 来自网关身份）
     *
     * @param updateDto 可更新字段
     */
    public void updateCurrentProfile(UserProfileUpdateDto updateDto) {
        Long userId = currentUserId();
        if (userId == null) {
            throw new BusinessException("未登录");
        }
        unwrapVoid(userServiceClient.updateProfile(userId, updateDto), "更新资料失败");
    }

    /**
     * 单用户精简信息
     *
     * @param userId 用户 ID
     * @return 精简信息
     */
    public UserBriefDTO getUserBrief(Long userId) {
        return unwrap(userServiceClient.getBrief(userId), "查询用户信息失败");
    }

    /**
     * 批量用户精简信息
     *
     * @param userIds 用户 ID 集合
     * @return 精简信息列表
     */
    public List<UserBriefDTO> getUserBriefs(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        String ids = userIds.stream().map(String::valueOf).collect(Collectors.joining(","));
        return unwrap(userServiceClient.getBriefs(ids), "查询用户信息失败");
    }

    // ==================== 日志/访问日志 ====================


    /**
     * 记录文章访问（由 {@code AccessLogWriter} 异步调用）
     *
     * @param articleId 文章 ID
     * @param userId    登录用户 ID（匿名 null）
     * @param pageUrl   页面 URL
     * @param ip        客户端 IP
     * @param referer   来源页
     * @param userAgent User-Agent
     */
    public void saveArticleAccess(Long articleId, Long userId, String pageUrl,
                                  String ip, String referer, String userAgent) {
        unwrapVoid(userServiceClient.saveArticleAccess(articleId, userId, pageUrl, ip, referer, userAgent),
                "写入访问日志失败");
    }

    // ==================== 工具方法 ====================

    /**
     * 当前登录用户 ID
     *
     * @return 用户 ID；未登录返回 null
     */
    private Long currentUserId() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getId();
        }
        return null;
    }

    /**
     * 统一解包 Result（返回 data）
     */
    private <T> T unwrap(Result<T> result, String defaultMessage) {
        if (result == null || result.getCode() == null || result.getCode() != 200) {
            throw new BusinessException(result != null && result.getMsg() != null ? result.getMsg() : defaultMessage);
        }
        return result.getData();
    }

    /**
     * 统一解包 Result（返回 data 字符串，空则返回默认成功文案）
     */
    private String unwrapMessage(Result<String> result, String defaultMessage) {
        if (result == null || result.getCode() == null || result.getCode() != 200) {
            throw new BusinessException(result != null && result.getMsg() != null ? result.getMsg() : defaultMessage);
        }
        return result.getData() != null ? result.getData() : "操作成功";
    }

    /**
     * 统一解包 Result（只关心成功/失败）
     */
    private void unwrapVoid(Result<Void> result, String defaultMessage) {
        if (result == null || result.getCode() == null || result.getCode() != 200) {
            throw new BusinessException(result != null && result.getMsg() != null ? result.getMsg() : defaultMessage);
        }
    }
}
