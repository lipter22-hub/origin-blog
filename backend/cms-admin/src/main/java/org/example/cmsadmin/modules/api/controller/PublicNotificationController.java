package org.example.cmsadmin.modules.api.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.annotation.RateLimit;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;

import org.example.cmsadmin.integration.interaction.InteractionGateway;
import org.example.cmsadmin.modules.notification.vo.NotificationVO;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

/**
 * 用户端通知公开 API
 * <p>
 * 复用已有 NotificationService，提供通知分页列表、标记已读、未读数量接口
 * </p>
 */
@RestController
@RequestMapping("/public/notifications")
@RequiredArgsConstructor
public class PublicNotificationController {

    private final InteractionGateway interactionGateway;

    /**
     * 获取当前用户的通知分页列表（按时间倒序）
     *
     * @param pageNum  页码（默认1）
     * @param pageSize 每页条数（默认10）
     * @return 通知分页结果
     */
    @GetMapping
    public Result<PageResult<NotificationVO>> list(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        PageResult<NotificationVO> page = interactionGateway.notificationPage(pageNum, pageSize);
        return Result.success(page);
    }

    /**
     * 获取未读通知数量（导航栏铃铛角标用）
     *
     * @return 未读数量
     */
    @GetMapping("/unread")
    public Result<Long> unreadCount() {
        Long userId = getCurrentUserId();
        if (userId == null) return Result.success(0L);
        // 调用 markAllAsRead 前先走 unreadAsRead，利用内部逻辑获取未读数量
        // 简化：直接返回未读数量，通过 getAllNotifications 中 filter 统计
        PageResult<NotificationVO> unread = interactionGateway.notificationUnread();
        return Result.success(unread.getTotal());
    }

    /**
     * 标记单条通知为已读
     *
     * @param id 通知ID
     */
    @PutMapping("/{id}/read")
    @RateLimit(capacity = 30, refillRate = 30, refillPeriod = 60)
    public Result<Void> markRead(@PathVariable Long id) {
        interactionGateway.markRead(id);
        return Result.success(null);
    }

    /**
     * 标记全部通知为已读
     */
    @PutMapping("/read-all")
    @RateLimit(capacity = 5, refillRate = 5, refillPeriod = 60)
    public Result<Void> markAllRead() {
        Long userId = getCurrentUserId();
        if (userId != null) {
            interactionGateway.markAllRead(userId);
        }
        return Result.success(null);
    }

    /** 从 SecurityContext 获取当前用户ID */
    private Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal) {
            return ((UserPrincipal) authentication.getPrincipal()).getId();
        }
        return null;
    }
}
