package org.example.cmsuser.internal.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsuser.modules.user.dto.UserBriefDTO;
import org.example.cmsuser.modules.user.service.UserService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 内部用户接口（服务间调用，Step 2b-5）
 *
 * <h3>访问控制</h3>
 * <p>
 * 路径以 `/internal/**` 开头：由专用的 SecurityFilterChain 强制校验内部 HMAC 签名，
 * 且**不要求用户身份**（不是浏览器调用）。网关路由里**永远不出现** `/internal/**`，
 * 外部无法通过 8080 访问（实测 404）。
 * </p>
 *
 * <h3>为什么需要</h3>
 * <p>
 * 内容域要刷新文章作者快照 / 展示作者昵称头像，但不能直接读 `cms_user`。
 * 由主站提供批量精简接口，内容域通过 Feign 调用（签名由共享拦截器自动加）。
 * </p>
 */
@Slf4j
@RestController
@RequestMapping("/internal/user")
@RequiredArgsConstructor
public class InternalUserController {

    private final UserService userService;

    /**
     * 批量查询用户精简信息
     *
     * @param ids 用户ID列表（逗号分隔，如 1,2,3；最多 200 个，防滥用）
     * @return 用户精简信息列表（查不到的跳过）
     */
    @GetMapping("/briefs")
    public Result<List<org.example.cmscontracts.user.UserBriefDTO>> briefs(
            @RequestParam("ids") String ids) {
        List<Long> userIds = new ArrayList<>();
        for (String part : ids.split(",")) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                userIds.add(Long.valueOf(trimmed));
            } catch (NumberFormatException ignored) {
                // 非法ID直接忽略，不抛错（内部接口按"尽力返回"处理）
            }
            if (userIds.size() >= 200) {
                break;
            }
        }
        if (userIds.isEmpty()) {
            return Result.success(List.of());
        }

        Map<Long, UserBriefDTO> briefMap = userService.getUserBriefs(userIds);
        List<org.example.cmscontracts.user.UserBriefDTO> result = new ArrayList<>();
        for (Long userId : userIds) {
            UserBriefDTO brief = briefMap.get(userId);
            if (brief == null) {
                continue;
            }
            result.add(new org.example.cmscontracts.user.UserBriefDTO(
                    brief.getId(), brief.getUsername(), brief.getNickname(), brief.getAvatar()));
        }
        log.debug("内部用户批量查询: 请求 {} 个, 返回 {} 个", userIds.size(), result.size());
        return Result.success(result);
    }

    /**
     * 查询单个用户精简信息（交互域 4.3 起使用）
     *
     * @param id 用户 ID
     * @return 用户精简信息（不存在时 data=null）
     */
    @GetMapping("/brief/{id}")
    public Result<org.example.cmscontracts.user.UserBriefDTO> brief(@PathVariable("id") Long id) {
        UserBriefDTO brief = userService.getUserBrief(id);
        if (brief == null) {
            return Result.success(null);
        }
        return Result.success(new org.example.cmscontracts.user.UserBriefDTO(
                brief.getId(), brief.getUsername(), brief.getNickname(), brief.getAvatar()));
    }

    /**
     * 查询邮件通知画像（仅邮件发送场景；含 email 敏感字段，走内部接口）
     *
     * @param id 用户 ID
     * @return 画像 Map（id/email/emailNotify/nickname/username；不存在时 data=null）
     */
    @GetMapping("/email-profile/{id}")
    public Result<Map<String, Object>> emailProfile(@PathVariable("id") Long id) {
        org.example.cmsuser.modules.user.dto.UserEmailProfileDTO profile = userService.getEmailProfile(id);
        if (profile == null) {
            return Result.success(null);
        }
        Map<String, Object> data = new java.util.HashMap<>();
        data.put("id", profile.getId());
        data.put("email", profile.getEmail());
        data.put("emailNotify", profile.getEmailNotify());
        data.put("nickname", profile.getNickname());
        data.put("username", profile.getUsername());
        return Result.success(data);
    }

    /**
     * 分批查询用户 ID（公告广播用）
     *
     * @param offset 偏移
     * @param size   数量
     * @return 用户 ID 列表
     */
    /**
     * 记录登录时间/IP（BFF 登录成功后调用）
     *
     * @param username 用户名
     * @param ip       客户端 IP
     * @return 成功结果
     */
    @PostMapping("/record-login")
    public Result<Void> recordLogin(@RequestParam("username") String username,
                                    @RequestParam(value = "ip", required = false) String ip) {
        userService.recordLogin(username, ip);
        return Result.success();
    }

    @GetMapping("/ids")
    public Result<List<Long>> ids(@RequestParam("offset") int offset, @RequestParam("size") int size) {
        return Result.success(userService.listUserIds(offset, size));
    }

    /**
     * 全站用户总数（仪表盘统计用）
     *
     * @return 用户数
     */
    @GetMapping("/count")
    public Result<Long> count() {
        return Result.success(userService.countAll());
    }

    /**
     * 公开用户主页资料（BFF 用户主页用）
     *
     * @param id 用户 ID
     * @return 用户资料
     */
    @GetMapping("/profile/{id}")
    public Result<org.example.cmsuser.modules.user.dto.UserProfileDTO> profile(@PathVariable("id") Long id) {
        return Result.success(userService.getPublicProfile(id));
    }

    /**
     * 更新当前登录用户资料（BFF 已从网关注入身份拿到 userId）
     *
     * @param userId    用户 ID
     * @param updateDto 可更新字段
     * @return 成功结果
     */
    @PutMapping("/profile")
    public Result<Void> updateProfile(@RequestParam("userId") Long userId,
                                      @RequestBody org.example.cmsuser.modules.user.dto.UserProfileUpdateDto updateDto) {
        userService.updateProfileByUserId(userId, updateDto);
        return Result.success();
    }
}
