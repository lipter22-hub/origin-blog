package org.example.cmsadmin.modules.api.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.annotation.RateLimit;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.modules.comment.dto.CommentLikeResultDTO;
import org.example.cmsadmin.modules.comment.dto.CommentCreateParam;
import org.example.cmsadmin.modules.comment.dto.CommentCreatedDTO;
import org.example.cmsadmin.integration.interaction.InteractionGateway;
import org.example.cmsadmin.modules.comment.vo.CommentVO;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 用户端评论公开 API
 * <p>
 * 提供评论树查询和发表评论/回复功能，发表评论需要 JWT 认证
 * </p>
 */
@RestController
@RequestMapping("/public/comments")
@RequiredArgsConstructor
public class PublicCommentController {

    private final InteractionGateway interactionGateway;

    /**
     * 获取文章评论树（嵌套结构）
     * <p>
     * 只返回 status=1（正常）的评论，前端渲染嵌套评论列表
     * </p>
     *
     * @param articleId 文章ID（路径参数）
     * @return 评论树列表
     */
    @GetMapping("/article/{articleId}")
    public Result<List<CommentVO>> getCommentTree(@PathVariable Long articleId) {
        List<CommentVO> tree = interactionGateway.commentTree(articleId);
        return Result.success(tree);
    }

    /**
     * 发表评论或回复
     * <p>
     * 需要 JWT 认证，自动从 Token 获取当前用户信息
     * </p>
     *
     * @param params 请求体：articleId(必填)、content(必填)、parentId(可选)、replyToUserId(可选)
     * @return 保存后的评论实体
     */
    @PostMapping
    @RateLimit(capacity = 5, refillRate = 5, refillPeriod = 10)
    public Result<CommentCreatedDTO> createComment(@RequestBody Map<String, Object> params) {
        // 阶段 1.5：入参用 DTO，不再 new 一个 Comment 实体
        // （实体的 12 个字段里有 status/deleted/auditorId/aiRisk 这些客户端不该决定的字段）
        CommentCreateParam param = new CommentCreateParam();
        param.setArticleId(Long.valueOf(params.get("articleId").toString()));
        param.setContent(params.get("content").toString());
        if (params.get("parentId") != null) {
            param.setParentId(Long.valueOf(params.get("parentId").toString()));
        }
        if (params.get("replyToUserId") != null) {
            param.setReplyToUserId(Long.valueOf(params.get("replyToUserId").toString()));
        }
        // 返回的也是精简 DTO；已核对前端发完评论只看 code，然后重新拉列表
        return Result.success(interactionGateway.createComment(param));
    }

    /**
     * 点赞/取消点赞评论（toggle 模式，需要 JWT 登录）
     * <p>
     * 已点赞 → 取消点赞，未点赞 → 执行点赞
     * </p>
     *
     * @param id 评论ID
     * @return { liked: true/false, count: 当前总点赞数 }
     */
    @PostMapping("/{id}/like")
    @RateLimit(capacity = 5, refillRate = 5, refillPeriod = 10)
    public Result<Map<String, Object>> likeComment(@PathVariable Long id) {
        // 获取当前用户
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            throw new BusinessException(401, "请先登录后再点赞");
        }
        Long userId = ((UserPrincipal) authentication.getPrincipal()).getId();

        // 阶段 1.10：整段"校验 + toggle + 重新计数"逻辑收口到评论域的 Service。
        // 改造前这里直接操作 CommentLikeMapper，而且用"先 selectCount 再 insert"，
        // 并发下同一个用户可能被插入两条点赞（现在改为 DELETE 行数判断 + 唯一索引兜底）。
        CommentLikeResultDTO result = interactionGateway.likeComment(id, userId);
        return Result.success(Map.of("liked", result.isLiked(), "count", (int) result.getCount()));
    }
}