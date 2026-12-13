package org.example.cmsadmin.integration.interaction;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.exception.BusinessException;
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
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * BFF 调交互域的统一适配层（阶段 4.3-B）。
 *
 * <p>把 Feign 的 {@code Result} 拆包、把业务错误码转成 {@code BusinessException}、
 * 把基础设施异常转成友好提示（不让 BFF 直接 500）。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InteractionGateway {

    private final InteractionBffClient client;

    /**
     * 统一调用包装：拆包 + 异常转换
     *
     * @param action 调用动作
     * @param call   Feign 调用
     * @param <T>    返回类型
     * @return 业务数据
     */
    private <T> T call(String action, Supplier<Result<T>> call) {
        try {
            Result<T> result = call.get();
            if (result == null) {
                throw new BusinessException("交互服务无响应：" + action);
            }
            if (result.getCode() != 200) {
                throw new BusinessException(result.getCode(), result.getMsg());
            }
            return result.getData();
        } catch (BusinessException e) {
            throw e;
        } catch (FeignException.NotFound e) {
            log.warn("交互域接口不存在: {}", action, e);
            throw new BusinessException("交互服务接口不可用：" + action);
        } catch (FeignException e) {
            log.warn("交互域调用失败: action={}, status={}", action, e.status(), e);
            throw new BusinessException("交互服务暂时不可用，请稍后重试");
        }
    }

    /**
     * 文章评论树
     *
     * @param articleId 文章 ID
     * @return 评论树
     */
    public List<CommentVO> commentTree(Long articleId) {
        return call("评论树", () -> client.commentTree(articleId));
    }

    /**
     * 发表评论/回复
     *
     * @param param 评论参数
     * @return 已创建评论
     */
    public CommentCreatedDTO createComment(CommentCreateParam param) {
        return call("发表评论", () -> client.createComment(param));
    }

    /**
     * 评论点赞切换
     *
     * @param commentId 评论 ID
     * @param userId    当前用户 ID
     * @return 点赞结果
     */
    public CommentLikeResultDTO likeComment(Long commentId, Long userId) {
        return call("评论点赞", () -> client.likeComment(commentId, userId));
    }

    /**
     * 是否已关注
     *
     * @param followerId 关注者
     * @param followedId 被关注者
     * @return 是否已关注
     */
    public boolean isFollowing(Long followerId, Long followedId) {
        Boolean value = call("关注状态", () -> client.isFollowing(followerId, followedId));
        return Boolean.TRUE.equals(value);
    }

    /**
     * 关注/取关切换
     *
     * @param followerId 关注者
     * @param followedId 被关注者
     * @return true=已关注 false=已取关
     */
    public boolean toggleFollow(Long followerId, Long followedId) {
        Boolean value = call("关注切换", () -> client.toggleFollow(followerId, followedId));
        return Boolean.TRUE.equals(value);
    }

    /**
     * 关注数
     *
     * @param userId 用户 ID
     * @return 关注数
     */
    public long countFollowing(Long userId) {
        Long value = call("关注数", () -> client.countFollowing(userId));
        return value == null ? 0L : value;
    }

    /**
     * 粉丝数
     *
     * @param userId 用户 ID
     * @return 粉丝数
     */
    public long countFollowers(Long userId) {
        Long value = call("粉丝数", () -> client.countFollowers(userId));
        return value == null ? 0L : value;
    }

    /**
     * 关注作者 ID 列表
     *
     * @param userId 用户 ID
     * @return 作者 ID 列表
     */
    public List<Long> listFollowingIds(Long userId) {
        return call("关注ID列表", () -> client.listFollowingIds(userId));
    }

    /**
     * 关注列表
     *
     * @param userId 用户 ID
     * @return 用户精简信息
     */
    public List<UserBriefDTO> listFollowing(Long userId) {
        return call("关注列表", () -> client.listFollowing(userId));
    }

    /**
     * 粉丝列表
     *
     * @param userId 用户 ID
     * @return 用户精简信息
     */
    public List<UserBriefDTO> listFollowers(Long userId) {
        return call("粉丝列表", () -> client.listFollowers(userId));
    }

    /**
     * 当前用户通知分页
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @return 通知分页
     */
    public PageResult<NotificationVO> notificationPage(Integer pageNum, Integer pageSize) {
        return call("通知分页", () -> client.notificationPage(pageNum, pageSize));
    }

    /**
     * 当前用户未读通知分页
     *
     * @return 未读通知分页
     */
    public PageResult<NotificationVO> notificationUnread() {
        return call("未读通知", () -> client.notificationUnread());
    }

    /**
     * 标记单条通知已读
     *
     * @param id 通知 ID
     */
    public void markRead(Long id) {
        call("通知已读", () -> client.markRead(id));
    }

    /**
     * 标记当前用户全部通知已读
     *
     * @param userId 用户 ID
     */
    public void markAllRead(Long userId) {
        call("全部已读", () -> client.markAllRead(userId));
    }

    /**
     * 提交举报
     *
     * @param reporterId 举报人
     * @param targetType 目标类型
     * @param targetId   目标 ID
     * @param reason     原因
     */
    public void submitReport(Long reporterId, String targetType, Long targetId, String reason) {
        Map<String, Object> body = Map.of(
                "reporterId", reporterId == null ? 0L : reporterId,
                "targetType", targetType == null ? "" : targetType,
                "targetId", targetId == null ? 0L : targetId,
                "reason", reason == null ? "" : reason);
        call("提交举报", () -> client.submitReport(body));
    }

    /**
     * 最近阅读历史
     *
     * @param userId 用户 ID
     * @param limit  条数
     * @return 阅读历史
     */
    public List<Map<String, Object>> recentReads(Long userId, int limit) {
        return call("阅读历史", () -> client.recentReads(userId, limit));
    }

    /**
     * 清空阅读历史
     *
     * @param userId 用户 ID
     */
    public void clearHistory(Long userId) {
        call("清空阅读历史", () -> client.clearHistory(userId));
    }
    /**
     * 评论审核内容（AI 审核用）
     *
     * @param commentId 评论 ID
     * @return 审核内容
     */
    public CommentAuditDTO auditContent(Long commentId) {
        return call("评论审核内容", () -> client.commentAuditContent(commentId));
    }

    /**
     * 写回 AI 风险等级
     *
     * @param commentId 评论 ID
     * @param risk      风险等级
     */
    public void updateCommentAiRisk(Long commentId, String risk) {
        call("写回AI风险", () -> client.updateCommentAiRisk(commentId, risk));
    }

    /**
     * 写回情感倾向
     *
     * @param commentId 评论 ID
     * @param sentiment 情感值
     */
    public void updateCommentSentiment(Long commentId, Integer sentiment) {
        call("写回情感", () -> client.updateCommentSentiment(commentId, sentiment));
    }

    /**
     * 评论总数
     *
     * @return 评论总数
     */
    public long countAllComments() {
        Long value = call("评论总数", client::countAllComments);
        return value == null ? 0L : value;
    }

    /**
     * 近期评论
     *
     * @param articleIds 文章 ID 列表
     * @param limit      条数
     * @return 评论精简信息
     */
    public List<CommentBriefDTO> recentComments(List<Long> articleIds, int limit) {
        Map<String, Object> body = Map.of(
                "articleIds", articleIds == null ? List.of() : articleIds,
                "limit", limit);
        return call("近期评论", () -> client.recentComments(body));
    }

    /**
     * 某用户未读通知数
     *
     * @param userId 用户 ID
     * @return 未读数
     */
    public long unreadNotificationCount(Long userId) {
        Long value = call("未读通知数", () -> client.unreadNotificationCount(userId));
        return value == null ? 0L : value;
    }

    /**
     * 审核结果通知
     *
     * @param type            通知类型
     * @param targetUserId    目标用户
     * @param articleId       文章 ID
     * @param auditorNickname 审核员昵称
     * @param articleTitle    文章标题
     * @param reason          原因
     */
    public void notifyAuditResult(int type, Long targetUserId, Long articleId,
                                  String auditorNickname, String articleTitle, String reason) {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("type", type);
        body.put("targetUserId", targetUserId == null ? 0L : targetUserId);
        body.put("articleId", articleId == null ? 0L : articleId);
        body.put("auditorNickname", auditorNickname == null ? "" : auditorNickname);
        body.put("articleTitle", articleTitle == null ? "" : articleTitle);
        body.put("reason", reason == null ? "" : reason);
        call("审核结果通知", () -> client.notifyAuditResult(body));
    }

    /**
     * 有效公告数
     *
     * @return 有效公告数
     */
    public long countActiveAnnouncements() {
        Long value = call("有效公告数", client::countActiveAnnouncements);
        return value == null ? 0L : value;
    }
}