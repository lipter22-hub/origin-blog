package org.example.cmsinteraction.modules.comment.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsinteraction.modules.comment.dto.CommentQueryParam;
import org.example.cmsinteraction.modules.comment.dto.CommentCreateParam;
import org.example.cmsinteraction.modules.comment.dto.CommentCreatedDTO;
import org.example.cmsinteraction.modules.comment.entity.Comment;
import org.example.cmsinteraction.modules.comment.service.CommentService;
import org.example.cmsinteraction.modules.comment.vo.CommentVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 评论管理控制器
 * <p>
 * 提供评论相关的 REST API：
 * <ul>
 *   <li>前端文章详情页：获取评论树、发表评论/回复</li>
 *   <li>管理端：分页查询、切换状态、删除</li>
 * </ul>
 * </p>
 */
@RestController
@RequestMapping("/comment")
@RequiredArgsConstructor
public class CommentController {

    private final CommentService commentService;

    /**
     * 获取文章评论树（嵌套结构）
     * <p>
     * 前端文章详情页调用，返回一级评论 + 嵌套子回复的树形数据，
     * 只返回 status=1（正常）的评论
     * </p>
     *
     * @param articleId 文章ID（路径参数）
     * @return Result 包装的评论树列表
     */
    @GetMapping("/article/{articleId}")
    public Result<List<CommentVO>> getCommentTree(@PathVariable Long articleId) {
        List<CommentVO> tree = commentService.getCommentTree(articleId);
        return Result.success(tree);
    }

    /**
     * 发表评论或回复
     * <p>
     * 接收 JSON body，根据是否传入 parentId 自动区分一级评论和回复：
     * <ul>
     *   <li>只传 articleId + content → 一级评论</li>
     *   <li>额外传 parentId + replyToUserId → 对某条评论的回复</li>
     * </ul>
     * 当前用户信息自动从 JWT token 中获取
     * </p>
     *
     * @param params 请求体，含 articleId(必填)、content(必填)、parentId(可选)、replyToUserId(可选)
     * @return Result 包装的已保存评论实体
     */
    @PostMapping
    public Result<CommentCreatedDTO> createComment(@RequestBody Map<String, Object> params) {
        // 阶段 1.5：入参/出参都改成 DTO（Service 签名不再吃 Comment 实体）
        CommentCreateParam param = new CommentCreateParam();
        // 必填字段
        param.setArticleId(Long.valueOf(params.get("articleId").toString()));
        param.setContent(params.get("content").toString());
        // 可选字段：回复时传入
        if (params.get("parentId") != null) {
            param.setParentId(Long.valueOf(params.get("parentId").toString()));
        }
        if (params.get("replyToUserId") != null) {
            param.setReplyToUserId(Long.valueOf(params.get("replyToUserId").toString()));
        }
        return Result.success(commentService.createComment(param));
    }

    /**
     * 管理端分页查询评论
     * <p>
     * 返回扁平分页列表，支持按文章ID和状态筛选，用于后台评论管理
     * </p>
     *
     * @param param 查询参数（页码、每页条数、文章ID、状态）
     * @return Result 包装的评论分页结果
     */
    @GetMapping("/page")
    public Result<PageResult<CommentVO>> page(CommentQueryParam param) {
        PageResult<CommentVO> page = commentService.pageComments(param);
        return Result.success(page);
    }

    /**
     * 切换评论的启用/禁用状态
     * <p>
     * 审核员可将违规评论禁用（status=0），被禁用的评论不会在前端展示。
     * 操作会记录到 cms_audit_log 审核日志表
     * </p>
     *
     * @param id     评论ID（路径参数）
     * @param reason 审核原因（请求参数，审核员填写）
     * @return Result 操作结果（成功无返回数据）
     */
    @PutMapping("/status/{id}")
    public Result<Void> toggleStatus(@PathVariable Long id, @RequestParam(required = false) String reason) {
        commentService.toggleStatus(id, reason);
        return Result.success();
    }

    /**
     * 删除评论（逻辑删除）
     * <p>
     * 删除后评论不再出现在任何查询结果中，但数据保留在数据库。
     * 操作会记录到 cms_audit_log 审核日志表
     * </p>
     *
     * @param id     评论ID（路径参数）
     * @param reason 审核原因（请求参数，审核员填写）
     * @return Result 操作结果
     */
    @DeleteMapping("/{id}")
    public Result<Void> deleteComment(@PathVariable Long id, @RequestParam(required = false) String reason) {
        commentService.deleteComment(id, reason);
        return Result.success();
    }
}