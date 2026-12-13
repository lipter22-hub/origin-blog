package org.example.cmsinteraction.internal.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsinteraction.modules.announcement.service.AnnouncementService;
import org.example.cmsinteraction.modules.comment.dto.CommentAuditDTO;
import org.example.cmsinteraction.modules.comment.dto.CommentBriefDTO;
import org.example.cmsinteraction.modules.comment.dto.CommentCreateParam;
import org.example.cmsinteraction.modules.comment.dto.CommentCreatedDTO;
import org.example.cmsinteraction.modules.comment.dto.CommentLikeResultDTO;
import org.example.cmsinteraction.modules.comment.service.CommentService;
import org.example.cmsinteraction.modules.comment.vo.CommentVO;
import org.example.cmsinteraction.modules.follow.service.UserFollowService;
import org.example.cmsinteraction.modules.notification.dto.NotificationQueryParam;
import org.example.cmsinteraction.modules.notification.service.NotificationService;
import org.example.cmsinteraction.modules.notification.vo.NotificationVO;
import org.example.cmsinteraction.modules.readhistory.service.ReadHistoryService;
import org.example.cmsinteraction.modules.report.service.ReportService;
import org.example.cmsinteraction.modules.user.dto.UserBriefDTO;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * BFF 专用内部接口（阶段 4.3-B）。
 *
 * <p>主站 BFF（admin）不再本地执行交互域读写，改为 Feign 调用本控制器：
 * 评论 / 关注 / 通知 / 举报 / 阅读历史。路径统一在 {@code /internal/interaction/**}，
 * 只对带 HMAC 签名的内部调用开放（网关永远不路由 /internal/**）。</p>
 *
 * <p>身份：admin 的 Feign 拦截器会把当前登录用户复制成 {@code X-User-*}，
 * 本服务的 header 身份过滤器还原成 SecurityContext，因此
 * {@code CommentService.createComment}、{@code NotificationService} 等
 * 依赖当前用户的实现无需改造。</p>
 */
@RestController
@RequestMapping("/internal/interaction")
@RequiredArgsConstructor
public class InternalInteractionController {

    private final CommentService commentService;
    private final UserFollowService userFollowService;
    private final NotificationService notificationService;
    private final ReportService reportService;
    private final ReadHistoryService readHistoryService;
    private final AnnouncementService announcementService;

    /**
     * 文章评论树
     *
     * @param articleId 文章 ID
     * @return 评论树
     */
    @GetMapping("/comments/tree/{articleId}")
    public Result<List<CommentVO>> commentTree(@PathVariable("articleId") Long articleId) {
        return Result.success(commentService.getCommentTree(articleId));
    }

    /**
     * 发表评论/回复（当前用户来自转发身份头）
     *
     * @param param 评论参数
     * @return 已创建评论
     */
    @PostMapping("/comments")
    public Result<CommentCreatedDTO> createComment(@RequestBody CommentCreateParam param) {
        return Result.success(commentService.createComment(param));
    }

    /**
     * 评论点赞切换
     *
     * @param id     评论 ID
     * @param userId 当前用户 ID
     * @return 点赞结果
     */
    @PostMapping("/comments/{id}/like")
    public Result<CommentLikeResultDTO> likeComment(@PathVariable("id") Long id,
                                                    @RequestParam("userId") Long userId) {
        return Result.success(commentService.toggleLike(id, userId));
    }

    /**
     * 是否已关注
     *
     * @param followerId 关注者
     * @param followedId 被关注者
     * @return 是否已关注
     */
    @GetMapping("/follow/check")
    public Result<Boolean> isFollowing(@RequestParam("followerId") Long followerId,
                                       @RequestParam("followedId") Long followedId) {
        return Result.success(userFollowService.isFollowing(followerId, followedId));
    }

    /**
     * 批量关注数/粉丝数（阶段 4.6：用户域用户列表经内部接口取数）
     *
     * @param ids 用户 ID 集合
     * @return [{userId, followingCount, followerCount}]
     */
    @GetMapping("/follow/counts")
    public Result<List<org.example.cmsinteraction.modules.follow.dto.FollowCountDTO>> followCounts(
            @RequestParam("ids") List<Long> ids) {
        return Result.success(userFollowService.batchFollowCounts(ids));
    }

    /**
     * 关注/取关切换
     *
     * @param followerId 关注者
     * @param followedId 被关注者
     * @return true=已关注 false=已取关
     */
    @PostMapping("/follow/toggle")
    public Result<Boolean> toggleFollow(@RequestParam("followerId") Long followerId,
                                        @RequestParam("followedId") Long followedId) {
        return Result.success(userFollowService.toggleFollow(followerId, followedId));
    }

    /**
     * 关注数
     *
     * @param userId 用户 ID
     * @return 关注数
     */
    @GetMapping("/follow/count/following/{userId}")
    public Result<Long> countFollowing(@PathVariable("userId") Long userId) {
        return Result.success(userFollowService.countFollowing(userId));
    }

    /**
     * 粉丝数
     *
     * @param userId 用户 ID
     * @return 粉丝数
     */
    @GetMapping("/follow/count/followers/{userId}")
    public Result<Long> countFollowers(@PathVariable("userId") Long userId) {
        return Result.success(userFollowService.countFollowers(userId));
    }

    /**
     * 关注作者 ID 列表（BFF 用于"关注 Tab"过滤）
     *
     * @param userId 用户 ID
     * @return 作者 ID 列表
     */
    @GetMapping("/follow/following-ids/{userId}")
    public Result<List<Long>> listFollowingIds(@PathVariable("userId") Long userId) {
        return Result.success(userFollowService.listFollowingIds(userId));
    }

    /**
     * 关注列表（含用户精简信息）
     *
     * @param userId 用户 ID
     * @return 用户精简信息列表
     */
    @GetMapping("/follow/following/{userId}")
    public Result<List<UserBriefDTO>> listFollowing(@PathVariable("userId") Long userId) {
        return Result.success(userFollowService.listFollowing(userId));
    }

    /**
     * 粉丝列表（含用户精简信息）
     *
     * @param userId 用户 ID
     * @return 用户精简信息列表
     */
    @GetMapping("/follow/followers/{userId}")
    public Result<List<UserBriefDTO>> listFollowers(@PathVariable("userId") Long userId) {
        return Result.success(userFollowService.listFollowers(userId));
    }

    /**
     * 当前用户通知分页（身份来自转发头）
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @return 通知分页
     */
    @GetMapping("/notifications/page")
    public Result<PageResult<NotificationVO>> notificationPage(
            @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
            @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize) {
        NotificationQueryParam param = new NotificationQueryParam();
        param.setPageNum(pageNum);
        param.setPageSize(pageSize);
        return Result.success(notificationService.getAllNotifications(param));
    }

    /**
     * 当前用户未读通知分页（BFF 的"未读数"用它取 total）
     *
     * @return 未读通知分页
     */
    @GetMapping("/notifications/unread")
    public Result<PageResult<NotificationVO>> notificationUnread() {
        NotificationQueryParam param = new NotificationQueryParam();
        param.setPageNum(1);
        param.setPageSize(1);
        return Result.success(notificationService.unreadAsRead(param));
    }

    /**
     * 标记单条通知已读
     *
     * @param id 通知 ID
     * @return 操作结果
     */
    @PostMapping("/notifications/{id}/read")
    public Result<Void> markRead(@PathVariable("id") Long id) {
        notificationService.markRead(id);
        return Result.success(null);
    }

    /**
     * 标记当前用户全部通知已读（身份来自转发头）
     *
     * @param userId 用户 ID
     * @return 操作结果
     */
    @PostMapping("/notifications/read-all")
    public Result<Void> markAllRead(@RequestParam("userId") Long userId) {
        notificationService.markAllAsRead(userId);
        return Result.success(null);
    }

    /**
     * 提交举报
     *
     * @param body {reporterId,targetType,targetId,reason}
     * @return 操作结果
     */
    @PostMapping("/reports")
    public Result<Void> submitReport(@RequestBody Map<String, Object> body) {
        Long reporterId = body.get("reporterId") == null ? null : Long.valueOf(body.get("reporterId").toString());
        String targetType = body.get("targetType") == null ? null : body.get("targetType").toString();
        Long targetId = body.get("targetId") == null ? null : Long.valueOf(body.get("targetId").toString());
        String reason = body.get("reason") == null ? null : body.get("reason").toString();
        reportService.submitReport(reporterId, targetType, targetId, reason);
        return Result.success(null);
    }

    /**
     * 最近阅读历史
     *
     * @param userId 用户 ID
     * @param limit  条数
     * @return 阅读历史
     */
    @GetMapping("/read-history/{userId}")
    public Result<List<Map<String, Object>>> recentReads(@PathVariable("userId") Long userId,
                                                         @RequestParam(value = "limit", defaultValue = "10") int limit) {
        return Result.success(readHistoryService.getRecentReads(userId, limit));
    }

    /**
     * 清空阅读历史
     *
     * @param userId 用户 ID
     * @return 操作结果
     */
    @DeleteMapping("/read-history/{userId}")
    public Result<Void> clearHistory(@PathVariable("userId") Long userId) {
        readHistoryService.clearHistory(userId);
        return Result.success(null);
    }
    /**
     * 评论审核内容（AI 审核用）
     *
     * @param commentId 评论 ID
     * @return 审核内容
     */
    @GetMapping("/comments/audit/{commentId}")
    public Result<CommentAuditDTO> auditContent(@PathVariable("commentId") Long commentId) {
        return Result.success(commentService.getAuditContent(commentId));
    }

    /**
     * 写回 AI 风险等级（AI 审核用）
     *
     * @param commentId 评论 ID
     * @param risk      风险等级
     * @return 操作结果
     */
    @PostMapping("/comments/{commentId}/ai-risk")
    public Result<Void> updateAiRisk(@PathVariable("commentId") Long commentId,
                                     @RequestParam("risk") String risk) {
        commentService.updateAiRisk(commentId, risk);
        return Result.success(null);
    }

    /**
     * 写回情感倾向（AI 审核用）
     *
     * @param commentId 评论 ID
     * @param sentiment 情感值
     * @return 操作结果
     */
    @PostMapping("/comments/{commentId}/sentiment")
    public Result<Void> updateSentiment(@PathVariable("commentId") Long commentId,
                                        @RequestParam("sentiment") Integer sentiment) {
        commentService.updateSentiment(commentId, sentiment);
        return Result.success(null);
    }

    /**
     * 评论总数（AI 工具用）
     *
     * @return 评论总数
     */
    @GetMapping("/comments/count")
    public Result<Long> countComments() {
        return Result.success(commentService.countAllComments());
    }

    /**
     * 近期评论（AI 工具用）
     *
     * @param body {articleIds:[...], limit:N}
     * @return 评论精简信息
     */
    @PostMapping("/comments/recent")
    public Result<List<CommentBriefDTO>> recentComments(@RequestBody Map<String, Object> body) {
        List<Long> ids = new java.util.ArrayList<>();
        Object raw = body.get("articleIds");
        if (raw instanceof java.util.Collection<?> c) {
            for (Object o : c) {
                if (o != null) {
                    ids.add(Long.valueOf(o.toString()));
                }
            }
        }
        int limit = body.get("limit") == null ? 5 : Integer.parseInt(body.get("limit").toString());
        return Result.success(commentService.getRecentByArticleIds(ids, limit));
    }

    /**
     * 某用户未读通知数（仪表盘用）
     *
     * @param userId 用户 ID
     * @return 未读数
     */
    @GetMapping("/notifications/unread-count/{userId}")
    public Result<Long> unreadCount(@PathVariable("userId") Long userId) {
        return Result.success(notificationService.countUnread(userId));
    }

    /**
     * 审核结果通知（审计消费调用）
     *
     * @param body {type,targetUserId,articleId,auditorNickname,articleTitle,reason}
     * @return 操作结果
     */
    @PostMapping("/notifications/audit-result")
    public Result<Void> notifyAuditResult(@RequestBody Map<String, Object> body) {
        int type = Integer.parseInt(String.valueOf(body.get("type")));
        Long targetUserId = toLong(body.get("targetUserId"));
        Long articleId = toLong(body.get("articleId"));
        String auditorNickname = body.get("auditorNickname") == null ? null : body.get("auditorNickname").toString();
        String articleTitle = body.get("articleTitle") == null ? null : body.get("articleTitle").toString();
        String reason = body.get("reason") == null ? null : body.get("reason").toString();
        notificationService.notifyAuditResult(type, targetUserId, articleId,
                auditorNickname, articleTitle, reason);
        return Result.success(null);
    }

    /**
     * 有效公告数（仪表盘用）
     *
     * @return 有效公告数
     */
    @GetMapping("/announcements/count-active")
    public Result<Long> countActiveAnnouncements() {
        return Result.success(announcementService.countActive());
    }

    /**
     * 将 Object 转成 Long（null 返回 null）
     *
     * @param value 原值
     * @return Long 或 null
     */
    private static Long toLong(Object value) {
        return value == null ? null : Long.valueOf(value.toString());
    }
}