package org.example.cmsadmin.modules.api.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.annotation.RateLimit;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.integration.interaction.InteractionGateway;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

/**
 * 用户关注公开 API
 * <p>
 * 提供关注/取关 toggle 接口，需 JWT 登录。
 * 路径 /public/follow 已由 SecurityConfig 放行，鉴权由方法内部处理。
 * </p>
 */
@RestController
@RequestMapping("/public/follow")
@RequiredArgsConstructor
public class PublicFollowController {

    private final InteractionGateway interactionGateway;

    /**
     * 检查当前用户是否已关注指定作者
     * <p>
     * 页面加载时调用，用于初始化关注按钮状态。未登录返回 false
     * </p>
     *
     * @param authorId 作者ID
     * @return { code: 200, data: true=已关注 / false=未关注 }
     */
    @GetMapping("/check/{authorId}")
    public Result<Boolean> checkFollow(@PathVariable Long authorId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            return Result.success(false);
        }
        UserPrincipal currentUser = (UserPrincipal) authentication.getPrincipal();
        boolean following = interactionGateway.isFollowing(currentUser.getId(), authorId);
        return Result.success(following);
    }

    /**
     * 关注/取关切换（toggle 模式）
     * <p>
     * 已关注 → 取消关注，未关注 → 执行关注。
     * 不允许关注自己
     * </p>
     *
     * @param authorId 被关注的作者ID
     * @return { code: 200, data: true（已关注）/ false（已取关） }
     */
    @PostMapping("/toggle/{authorId}")
    @RateLimit(capacity = 10, refillRate = 5, refillPeriod = 60)
    public Result<Boolean> toggleFollow(@PathVariable Long authorId) {
        // 获取当前登录用户
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            throw new BusinessException(401, "请先登录后再关注作者");
        }
        UserPrincipal currentUser = (UserPrincipal) authentication.getPrincipal();
        Long userId = currentUser.getId();

        // 不允许关注自己
        if (userId.equals(authorId)) {
            throw new BusinessException("不能关注自己");
        }

        boolean result = interactionGateway.toggleFollow(userId, authorId);
        return Result.success(result);
    }
}
