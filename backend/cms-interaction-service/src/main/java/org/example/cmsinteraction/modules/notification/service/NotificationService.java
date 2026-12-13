package org.example.cmsinteraction.modules.notification.service;

import org.example.cmsadmin.common.result.PageResult;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.example.cmsinteraction.modules.notification.dto.NotificationQueryParam;
import org.example.cmsinteraction.modules.notification.entity.Notification;
import org.example.cmsinteraction.modules.notification.vo.NotificationVO;

import java.util.List;

public interface NotificationService {

    /**
     * 分页查询通知
     *
     * @param param 查询参数
     * @return 通知分页结果
     */
//    IPage<NotificationVO> pageNotifications(NotificationQueryParam param);

    /**
     * 将指定ID的通知标记为已读
     *
     * @param ids 通知ID列表
     */
    void markRead(List<Long> ids);

    /**
     * 将指定用户的所有通知标记为已读
     *
     * @param userId 用户ID
     */
    void markAllAsRead(Long userId);

    /**
     * 将指定ID的通知标记为已读
     *
     * @param id 通知ID
     */
    void markRead(Long id);

    /**
     * 获取当前用户ID
     *
     * @return 当前用户ID
     */
    Long getCurrentUserId();

    /**
     * 获取当前用户所有通知已读
     *
     * @param pageParam 分页参数
     * @return 未读通知列表
     */
    PageResult<NotificationVO> unreadAsRead(NotificationQueryParam pageParam);

    /**
     * 获取当前用户所有通知
     *
     * @param pageParam 分页参数
     * @return 通知列表
     */
    PageResult<NotificationVO> getAllNotifications(NotificationQueryParam pageParam);

    // ==================================================================
    // 以下是「供其他模块调用」的接口（阶段 1.3b 新增）
    //
    // 背景：文章模块的 LikeConsumer 以前直接 import NotificationMapper +
    // Notification 实体，自己查"有没有未读点赞通知"、自己 delete、自己 save、
    // 还自己调 pushService 推 WebSocket。
    //
    // 这些其实全是【通知域自己的规则】：点赞通知要按 (接收人, 文章, type=3, 未读)
    // 去重、取消点赞要删掉未读通知、变更后要推 WebSocket。
    // 现在收口到这里，文章模块只需要说"有人点赞了/取消点赞了"。
    // ==================================================================

    /**
     * 创建或更新"文章被点赞"通知（同一篇文章的未读点赞通知会被去重合并）
     *
     * <p>行为与原 {@code LikeConsumer.handleLikeCreate} 完全一致：
     * 已有未读通知 → 更新内容并累加 likeCount；没有 → 新建。
     * 两种情况都会向作者推送 WebSocket 消息。自己点赞自己不会走到这里
     * （上游 {@code ArticleServiceImpl} 已经过滤）。</p>
     *
     * @param authorUserId 接收通知的作者用户ID
     * @param articleId    被点赞的文章ID
     * @param likerNickname 点赞者昵称（用于通知文案）
     * @param articleTitle  文章标题（用于通知文案）
     */
    void upsertLikeNotification(Long authorUserId, Long articleId,
                                String likerNickname, String articleTitle);

    /**
     * 删除"文章被点赞"的未读通知（取消点赞时调用）
     *
     * <p>行为与原 {@code LikeConsumer.handleUnlike} 完全一致：
     * 按 (接收人, 文章, type=3, 未读) 精确删除。已读的历史通知保留。</p>
     *
     * @param authorUserId 接收通知的作者用户ID
     * @param articleId    被取消点赞的文章ID
     */
    void removeLikeNotification(Long authorUserId, Long articleId);
    // ==================================================================
    // 供其他模块投递通知的语义接口（阶段 1.5 新增）
    //
    // 背景：announcement / audit / comment / follow 四个消费者以前各自
    //   new Notification() → setType(...) → setTitle(...) → save()
    // 等于别的模块在"拼通知表的行"：既要知道 type 的编码，又要知道
    // isRead / likeCount 的默认值，还要自己拼标题文案。
    //
    // 现在改成"只说发生了什么"，标题、内容、type 全部由通知域决定。
    // 这和 1.3b 给点赞做的 upsertLikeNotification 是同一套路。
    // ==================================================================

    /** 通知类型：系统公告 */
    int TYPE_SYSTEM = 1;

    /** 通知类型：评论回复 */
    int TYPE_COMMENT_REPLY = 2;

    /** 通知类型：点赞（upsertLikeNotification 使用） */
    int TYPE_LIKE = 3;

    /** 通知类型：文章被下架 */
    int TYPE_ARTICLE_OFFLINE = 4;

    /** 通知类型：评论被禁用 */
    int TYPE_COMMENT_DISABLED = 5;

    /** 通知类型：评论被删除 */
    int TYPE_COMMENT_DELETED = 6;

    /** 通知类型：新增关注 */
    int TYPE_NEW_FOLLOWER = 7;

    /**
     * 批量给一批用户发系统公告通知（type=1）
     *
     * @param userIds 接收者ID集合（调用方自己控制分页，避免一次拉全站）
     * @param title   公告标题
     * @param content 公告内容
     */
    void notifyAnnouncement(java.util.Collection<Long> userIds, String title, String content);

    /**
     * 通知"你的评论收到回复"（type=2），保存后推 WebSocket
     *
     * @param toUserId          被回复的用户ID
     * @param articleId         所属文章ID（前端点击通知跳转用）
     * @param commenterNickname 回复者昵称
     * @param articleTitle      文章标题
     * @param contentSnippet    回复内容摘要
     */
    void notifyCommentReply(Long toUserId, Long articleId, String commenterNickname,
                            String articleTitle, String contentSnippet);

    /**
     * 通知审核结果（type=4 文章下架 / 5 评论禁用 / 6 评论删除）
     *
     * <p>type 决定标题与文案措辞，这部分由通知域负责；调用方只提供事实。</p>
     *
     * @param type             通知类型（4/5/6，其他值忽略）
     * @param targetUserId     被处理的用户ID
     * @param articleId        相关文章ID
     * @param auditorNickname  审核员昵称
     * @param articleTitle     文章标题
     * @param reason           处理原因（可为空）
     */
    void notifyAuditResult(int type, Long targetUserId, Long articleId,
                           String auditorNickname, String articleTitle, String reason);

    /**
     * 通知"有人关注了你"（type=7），保存后推 WebSocket
     *
     * @param followedUserId   被关注的用户ID
     * @param followerNickname 关注者昵称
     */
    void notifyNewFollower(Long followedUserId, String followerNickname);

    /**
     * 某用户未读通知数（供仪表盘统计）
     *
     * @param userId 用户ID
     * @return 未读数
     */
    long countUnread(Long userId);
}
