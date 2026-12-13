package org.example.cmsadmin.integration.interaction;

import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.modules.comment.dto.CommentAuditDTO;
import org.example.cmsadmin.modules.comment.dto.CommentBriefDTO;
import org.example.cmsadmin.modules.comment.dto.CommentCreateParam;
import org.example.cmsadmin.modules.comment.dto.CommentCreatedDTO;
import org.example.cmsadmin.modules.comment.dto.CommentLikeResultDTO;
import org.example.cmsadmin.modules.comment.vo.CommentVO;
import org.example.cmsadmin.modules.notification.vo.NotificationVO;
import org.example.cmsadmin.modules.user.dto.UserBriefDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

/**
 * 交互域内部接口 Feign 客户端（阶段 4.3-B）。
 *
 * <p>路径统一在 interaction-service 的 {@code /internal/interaction/**}。
 * HMAC 签名由 {@code cms-common-web} 的 Feign 自动配置统一加；
 * 当前登录用户由 {@code ContentFeignIdentityConfig} 的全局拦截器复制为 {@code X-User-*}。</p>
 */
@FeignClient(name = "cms-interaction-service", contextId = "interactionBffClient")
public interface InteractionBffClient {

    /**
     * 文章评论树
     *
     * @param articleId 文章 ID
     * @return 评论树
     */
    @GetMapping("/internal/interaction/comments/tree/{articleId}")
    Result<List<CommentVO>> commentTree(@PathVariable("articleId") Long articleId);

    /**
     * 发表评论/回复
     *
     * @param param 评论参数
     * @return 已创建评论
     */
    @PostMapping("/internal/interaction/comments")
    Result<CommentCreatedDTO> createComment(@RequestBody CommentCreateParam param);

    /**
     * 评论点赞切换
     *
     * @param id     评论 ID
     * @param userId 当前用户 ID
     * @return 点赞结果
     */
    @PostMapping("/internal/interaction/comments/{id}/like")
    Result<CommentLikeResultDTO> likeComment(@PathVariable("id") Long id,
                                             @RequestParam("userId") Long userId);

    /**
     * 是否已关注
     *
     * @param followerId 关注者
     * @param followedId 被关注者
     * @return 是否已关注
     */
    @GetMapping("/internal/interaction/follow/check")
    Result<Boolean> isFollowing(@RequestParam("followerId") Long followerId,
                                @RequestParam("followedId") Long followedId);

    /**
     * 关注/取关切换
     *
     * @param followerId 关注者
     * @param followedId 被关注者
     * @return true=已关注 false=已取关
     */
    @PostMapping("/internal/interaction/follow/toggle")
    Result<Boolean> toggleFollow(@RequestParam("followerId") Long followerId,
                                 @RequestParam("followedId") Long followedId);

    /**
     * 关注数
     *
     * @param userId 用户 ID
     * @return 关注数
     */
    @GetMapping("/internal/interaction/follow/count/following/{userId}")
    Result<Long> countFollowing(@PathVariable("userId") Long userId);

    /**
     * 粉丝数
     *
     * @param userId 用户 ID
     * @return 粉丝数
     */
    @GetMapping("/internal/interaction/follow/count/followers/{userId}")
    Result<Long> countFollowers(@PathVariable("userId") Long userId);

    /**
     * 关注作者 ID 列表
     *
     * @param userId 用户 ID
     * @return 作者 ID 列表
     */
    @GetMapping("/internal/interaction/follow/following-ids/{userId}")
    Result<List<Long>> listFollowingIds(@PathVariable("userId") Long userId);

    /**
     * 关注列表
     *
     * @param userId 用户 ID
     * @return 用户精简信息
     */
    @GetMapping("/internal/interaction/follow/following/{userId}")
    Result<List<UserBriefDTO>> listFollowing(@PathVariable("userId") Long userId);

    /**
     * 粉丝列表
     *
     * @param userId 用户 ID
     * @return 用户精简信息
     */
    @GetMapping("/internal/interaction/follow/followers/{userId}")
    Result<List<UserBriefDTO>> listFollowers(@PathVariable("userId") Long userId);

    /**
     * 当前用户通知分页
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @return 通知分页
     */
    @GetMapping("/internal/interaction/notifications/page")
    Result<PageResult<NotificationVO>> notificationPage(@RequestParam("pageNum") Integer pageNum,
                                                        @RequestParam("pageSize") Integer pageSize);

    /**
     * 当前用户未读通知分页
     *
     * @return 未读通知分页
     */
    @GetMapping("/internal/interaction/notifications/unread")
    Result<PageResult<NotificationVO>> notificationUnread();

    /**
     * 标记单条通知已读
     *
     * @param id 通知 ID
     * @return 操作结果
     */
    @PostMapping("/internal/interaction/notifications/{id}/read")
    Result<Void> markRead(@PathVariable("id") Long id);

    /**
     * 标记当前用户全部通知已读
     *
     * @param userId 用户 ID
     * @return 操作结果
     */
    @PostMapping("/internal/interaction/notifications/read-all")
    Result<Void> markAllRead(@RequestParam("userId") Long userId);

    /**
     * 提交举报
     *
     * @param body {reporterId,targetType,targetId,reason}
     * @return 操作结果
     */
    @PostMapping("/internal/interaction/reports")
    Result<Void> submitReport(@RequestBody Map<String, Object> body);

    /**
     * 最近阅读历史
     *
     * @param userId 用户 ID
     * @param limit  条数
     * @return 阅读历史
     */
    @GetMapping("/internal/interaction/read-history/{userId}")
    Result<List<Map<String, Object>>> recentReads(@PathVariable("userId") Long userId,
                                                  @RequestParam("limit") int limit);

    /**
     * 清空阅读历史
     *
     * @param userId 用户 ID
     * @return 操作结果
     */
    @DeleteMapping("/internal/interaction/read-history/{userId}")
    Result<Void> clearHistory(@PathVariable("userId") Long userId);
    /**
     * 评论审核内容（AI 审核用）
     *
     * @param commentId 评论 ID
     * @return 审核内容
     */
    @GetMapping("/internal/interaction/comments/audit/{commentId}")
    Result<CommentAuditDTO> commentAuditContent(@PathVariable("commentId") Long commentId);

    /**
     * 写回 AI 风险等级
     *
     * @param commentId 评论 ID
     * @param risk      风险等级
     * @return 操作结果
     */
    @PostMapping("/internal/interaction/comments/{commentId}/ai-risk")
    Result<Void> updateCommentAiRisk(@PathVariable("commentId") Long commentId,
                                     @RequestParam("risk") String risk);

    /**
     * 写回情感倾向
     *
     * @param commentId 评论 ID
     * @param sentiment 情感值
     * @return 操作结果
     */
    @PostMapping("/internal/interaction/comments/{commentId}/sentiment")
    Result<Void> updateCommentSentiment(@PathVariable("commentId") Long commentId,
                                        @RequestParam("sentiment") Integer sentiment);

    /**
     * 评论总数
     *
     * @return 评论总数
     */
    @GetMapping("/internal/interaction/comments/count")
    Result<Long> countAllComments();

    /**
     * 近期评论
     *
     * @param body {articleIds:[...], limit:N}
     * @return 评论精简信息
     */
    @PostMapping("/internal/interaction/comments/recent")
    Result<List<CommentBriefDTO>> recentComments(@RequestBody Map<String, Object> body);

    /**
     * 某用户未读通知数
     *
     * @param userId 用户 ID
     * @return 未读数
     */
    @GetMapping("/internal/interaction/notifications/unread-count/{userId}")
    Result<Long> unreadNotificationCount(@PathVariable("userId") Long userId);

    /**
     * 审核结果通知
     *
     * @param body {type,targetUserId,articleId,auditorNickname,articleTitle,reason}
     * @return 操作结果
     */
    @PostMapping("/internal/interaction/notifications/audit-result")
    Result<Void> notifyAuditResult(@RequestBody Map<String, Object> body);

    /**
     * 有效公告数
     *
     * @return 有效公告数
     */
    @GetMapping("/internal/interaction/announcements/count-active")
    Result<Long> countActiveAnnouncements();
}