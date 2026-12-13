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

import java.util.Map;

/**
 * 用户端内容举报公开 API
 * <p>
 * 提供举报提交接口，JWT 登录后可举报文章或评论
 * </p>
 */
@RestController
@RequestMapping("/public/report")
@RequiredArgsConstructor
public class PublicReportController {

    private final InteractionGateway interactionGateway;

    /**
     * 提交举报
     * <p>
     * 用户举报违规文章或评论，同一用户对同一目标不可重复举报。
     * </p>
     *
     * @param body { targetType: "ARTICLE"|"COMMENT", targetId: Long, reason: String }
     */
    @PostMapping
    @RateLimit(capacity = 3, refillRate = 3, refillPeriod = 60)
    public Result<Void> submitReport(@RequestBody Map<String, Object> body) {
        Long userId = getCurrentUserId();
        if (userId == null) throw new BusinessException(401, "请先登录");

        String targetType = (String) body.get("targetType");
        Long targetId = body.get("targetId") instanceof Integer
                ? ((Integer) body.get("targetId")).longValue()
                : (Long) body.get("targetId");
        String reason = (String) body.get("reason");

        if (targetType == null || targetId == null) {
            throw new BusinessException("举报目标类型和目标ID不能为空");
        }
        if (!"ARTICLE".equals(targetType) && !"COMMENT".equals(targetType)) {
            throw new BusinessException("举报目标类型无效，仅支持 ARTICLE 或 COMMENT");
        }

        interactionGateway.submitReport(userId, targetType, targetId, reason);
        return Result.success(null);
    }

    private Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal) {
            return ((UserPrincipal) authentication.getPrincipal()).getId();
        }
        return null;
    }
}
