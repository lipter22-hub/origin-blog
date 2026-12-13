package org.example.cmsinteraction.modules.notification.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsinteraction.modules.notification.dto.MarkReadRequest;
import org.example.cmsinteraction.modules.notification.dto.NotificationQueryParam;
import org.example.cmsinteraction.modules.notification.service.NotificationService;
import org.example.cmsinteraction.modules.notification.vo.NotificationVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/notification")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;


    /**
     * 分页查询未读通知
     *
     * @param pageParam 查询参数
     * @return 通知分页结果
     */
    @GetMapping("/unread")
    public Result<PageResult<NotificationVO>> unread(NotificationQueryParam pageParam) {
        PageResult<NotificationVO> page =  notificationService.unreadAsRead(pageParam);

        return Result.success(page);
    }

    /**
     * 分页查询所有通知
     *
     * @param pageParam 查询参数
     * @return 通知分页结果
     */
    @GetMapping("/all")
    public Result<PageResult<NotificationVO>> all(NotificationQueryParam pageParam) {
        PageResult<NotificationVO> page =  notificationService.getAllNotifications(pageParam);
        return Result.success(page);
    }

    /**
     * 标记已读
     *
     * @param params 参数
     * @return 响应结果
     */
    @PutMapping("/mark-read")
    public Result markRead(@RequestBody Map<String, Object> params) {
        Long userId = notificationService.getCurrentUserId();
        if (Boolean.TRUE.equals(params.get("all"))) {
            // 全部已读
            notificationService.markAllAsRead(userId);
        } else if (params.containsKey("id")) {
            // 单条已读
            Long id = Long.valueOf(params.get("id").toString());
            notificationService.markRead(id);
        } else {
            // 可选：支持批量 ids 数组
            Object idsObj = params.get("ids");
            if (idsObj instanceof List && !((List<?>) idsObj).isEmpty()) {
                List<Long> ids = ((List<?>) idsObj).stream()
                        .map(o -> Long.valueOf(o.toString()))
                        .collect(Collectors.toList());
                notificationService.markRead(ids);
            } else {
                return Result.error("参数错误");
            }
        }
        return Result.success();
    }
}
