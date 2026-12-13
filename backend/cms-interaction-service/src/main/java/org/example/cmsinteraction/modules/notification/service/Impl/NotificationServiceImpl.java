package org.example.cmsinteraction.modules.notification.service.Impl;

import org.example.cmsadmin.common.result.PageResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.Result;
import org.springframework.security.core.Authentication;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsinteraction.modules.notification.dto.NotificationQueryParam;
import org.example.cmsinteraction.modules.notification.entity.Notification;
import org.example.cmsinteraction.modules.notification.mapper.NotificationMapper;
import org.example.cmsinteraction.modules.notification.service.NotificationPushService;
import org.example.cmsinteraction.modules.notification.service.NotificationService;
import org.example.cmsinteraction.modules.notification.vo.NotificationVO;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.beans.BeanUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl extends ServiceImpl<NotificationMapper, Notification> implements NotificationService {

    /**
     * 通知类型：点赞。
     * <p>项目里 type 的含义（见 CLAUDE.md）：1=系统 2=评论回复 3=点赞 4=下架
     * 5=禁用评论 6=删除评论 7=关注。这里抽成常量，避免魔法数字 3 散落各处。</p>
     */
    private static final int LIKE_NOTIFICATION_TYPE = 3;

    /**
     * WebSocket 推送服务。
     * <p>阶段 1.3b 之前是由文章模块的 LikeConsumer 直接调用的 ——
     * 等于让文章模块知道了"通知要怎么推"。现在收口到通知域内部。</p>
     */
    private final NotificationPushService pushService;


    /**
     * 分页查询通知
     * @param param
     * @return
     */
//    @Override
//    public IPage<NotificationVO> pageNotifications(NotificationQueryParam param) {
//        Long userId = getCurrentUserId(); // 从 SecurityContext 获取当前用户ID
//
//        Page<Notification> page = new Page<>(param.getPageNum(), param.getPageSize());
//        LambdaQueryWrapper<Notification> wrapper = new LambdaQueryWrapper<>();
//        wrapper.eq(Notification::getUserId, userId)  // 只查询当前用户的通知
//                .eq(param.getIsRead() != null, Notification::getIsRead, param.getIsRead())
//                .orderByDesc(Notification::getCreateTime);
//
//        IPage<Notification> notificationPage = this.page(page, wrapper);
//
//        // 转换为 VO
//        IPage<NotificationVO> voPage = new Page<>(notificationPage.getCurrent(), notificationPage.getSize(), notificationPage.getTotal());
//        voPage.setRecords(notificationPage.getRecords().stream()
//                .map(notification -> {
//                    NotificationVO vo = new NotificationVO();
//                    BeanUtils.copyProperties(notification, vo);
//                    return vo;
//                })
//                .collect(Collectors.toList()));
//
//        return voPage;
//    }


    /**
     * 将指定ID的通知标记为已读
     * @param id 通知ID
     */
    public void markRead(Long id) {
        Notification notification = new Notification();
        notification.setId(id);
        notification.setIsRead(1);
        updateById(notification);
    }

    // 批量标记已读
    public void markRead(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        LambdaUpdateWrapper<Notification> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(Notification::getIsRead, 1)
                .in(Notification::getId, ids);
        update(wrapper);
    }

    /**
     * 将当前用户的所有未读通知标记为已读
     * @param userId 用户ID
     */
    public void markAllAsRead(Long userId) {
        LambdaUpdateWrapper<Notification> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(Notification::getIsRead, 1)
                .eq(Notification::getUserId, userId)
                .eq(Notification::getIsRead, 0);
        update(wrapper);
    }

    /**
     * 查询当前用户未读 通知
     * @param pageParam
     * @return
     */
    private IPage<NotificationVO> unreadAsReadRaw(NotificationQueryParam pageParam) {
        Long userId = getCurrentUserId();
        Page<Notification> page = new Page<>(pageParam.getPageNum(), pageParam.getPageSize());
        LambdaQueryWrapper<Notification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Notification::getUserId, userId)
                .eq(Notification::getIsRead, 0)
                .orderByDesc(Notification::getCreateTime);
        IPage<Notification> notificationPage = this.page(page, wrapper);
        return convertToVO(notificationPage);
    }

    /**
     * 获取所有通知
     * @param pageParam
     * @return
     */
    private IPage<NotificationVO> getAllNotificationsRaw(NotificationQueryParam pageParam) {
        Long userId = getCurrentUserId();
        Page<Notification> page = new Page<>(pageParam.getPageNum(), pageParam.getPageSize());
        LambdaQueryWrapper<Notification> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Notification::getUserId, userId)
                .orderByDesc(Notification::getCreateTime);
        IPage<Notification> notificationPage = this.page(page, wrapper);
        return convertToVO(notificationPage);
    }

    /**
     * 获取当前用户ID
     * @return
     */
    public Long getCurrentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal) {
            return ((UserPrincipal) auth.getPrincipal()).getId();
        }
        throw new BusinessException("用户未登录");
    }

    /**
     * 抽取公共转换方法
     * @param page
     * @return
     */
    private IPage<NotificationVO> convertToVO(IPage<Notification> page) {
        IPage<NotificationVO> voPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        voPage.setRecords(page.getRecords().stream()
                .map(notification -> {
                    NotificationVO vo = new NotificationVO();
                    BeanUtils.copyProperties(notification, vo);
                    return vo;
                })
                .collect(Collectors.toList()));
        return voPage;
    }

    // ==================================================================
    // 供其他模块调用的接口实现（阶段 1.3b）
    //
    // 逻辑从文章模块的 LikeConsumer 原样搬来。搬的理由不是"代码好看"，
    // 而是这几条规则本来就属于通知域：
    //   · 点赞通知按 (接收人, 文章, type=3, 未读) 去重
    //   · 取消点赞只删未读通知，已读的历史记录保留
    //   · 变更后要推 WebSocket
    // 放在文章模块的结果是：文章模块必须知道 cms_notification 的字段和去重规则，
    // 拆服务后（content-service → interaction-service）这段代码只能推倒重写。
    // ==================================================================

    /**
     * {@inheritDoc}
     */
    @Override
    public void upsertLikeNotification(Long authorUserId, Long articleId,
                                       String likerNickname, String articleTitle) {
        if (authorUserId == null || articleId == null) {
            return;
        }
        String content = likerNickname + " 赞了你的文章《" + articleTitle + "》";

        // 查找是否已有同一文章、同一类型的未读通知（去重）
        Notification existing = baseMapper.selectOne(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, authorUserId)
                .eq(Notification::getArticleId, articleId)
                .eq(Notification::getType, LIKE_NOTIFICATION_TYPE)
                .eq(Notification::getIsRead, 0)
                .last("LIMIT 1"));

        if (existing != null) {
            // 已有未读通知：更新内容 + 累加点赞数（合并展示，避免刷屏）
            existing.setContent(content);
            existing.setLikeCount((existing.getLikeCount() != null ? existing.getLikeCount() : 1) + 1);
            updateById(existing);
            pushService.push(existing);
        } else {
            // 新建
            Notification notification = new Notification();
            notification.setUserId(authorUserId);
            notification.setArticleId(articleId);
            notification.setType(LIKE_NOTIFICATION_TYPE);
            notification.setTitle("收到点赞");
            notification.setContent(content);
            notification.setIsRead(0);
            notification.setLikeCount(1);
            save(notification);
            pushService.push(notification);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeLikeNotification(Long authorUserId, Long articleId) {
        if (authorUserId == null || articleId == null) {
            return;
        }
        baseMapper.delete(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, authorUserId)
                .eq(Notification::getArticleId, articleId)
                .eq(Notification::getType, LIKE_NOTIFICATION_TYPE)
                .eq(Notification::getIsRead, 0));
    }
    // ==================================================================
    // 供其他模块投递通知（阶段 1.5）
    //
    // 全部走 buildNotification 统一填：userId / articleId / type / title /
    // content / isRead=0 / likeCount=0。
    // 别的模块不再需要知道这些字段的默认值。
    // ==================================================================

    /**
     * 造一条未读通知（统一填默认值）
     *
     * @param userId    接收者
     * @param articleId 关联文章（可为 null）
     * @param type      通知类型
     * @param title     标题
     * @param content   内容
     * @return 未持久化的通知实体
     */
    private Notification buildNotification(Long userId, Long articleId, int type,
                                           String title, String content) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setArticleId(articleId);
        notification.setType(type);
        notification.setTitle(title);
        notification.setContent(content);
        notification.setIsRead(0);
        notification.setLikeCount(0);
        return notification;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void notifyAnnouncement(Collection<Long> userIds, String title, String content) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        List<Notification> list = new ArrayList<>(userIds.size());
        for (Long userId : userIds) {
            if (userId == null) {
                continue;
            }
            list.add(buildNotification(userId, null, TYPE_SYSTEM, title, content));
        }
        if (!list.isEmpty()) {
            // 批量插入，每批 500 —— 公告可能面向全站用户，逐条 insert 会打爆数据库
            saveBatch(list, 500);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void notifyCommentReply(Long toUserId, Long articleId, String commenterNickname,
                                   String articleTitle, String contentSnippet) {
        if (toUserId == null) {
            return;
        }
        String content = commenterNickname + " 在文章《" + articleTitle + "》中回复了你：" + contentSnippet;
        Notification notification = buildNotification(toUserId, articleId,
                TYPE_COMMENT_REPLY, "收到评论回复", content);
        save(notification);
        pushService.push(notification);
    }

    /**
     * {@inheritDoc}
     *
     * <p>type 决定标题与文案措辞 —— 这部分属于通知域的展示规则，不再是调用方的事。</p>
     */
    @Override
    public void notifyAuditResult(int type, Long targetUserId, Long articleId,
                                  String auditorNickname, String articleTitle, String reason) {
        if (targetUserId == null) {
            return;
        }
        String reasonSuffix = (reason != null && !reason.isEmpty()) ? "，原因：" + reason : "";
        String title;
        String content;
        switch (type) {
            case TYPE_ARTICLE_OFFLINE:
                title = "文章被下架";
                content = auditorNickname + " 下架了你的文章《" + articleTitle + "》" + reasonSuffix;
                break;
            case TYPE_COMMENT_DISABLED:
                title = "评论被禁用";
                content = auditorNickname + " 禁用了你在文章《" + articleTitle + "》中的评论" + reasonSuffix;
                break;
            case TYPE_COMMENT_DELETED:
                title = "评论被删除";
                content = auditorNickname + " 删除了你在文章《" + articleTitle + "》中的评论" + reasonSuffix;
                break;
            default:
                // 未知类型不落库（与原 AuditConsumer 的行为一致）
                return;
        }
        save(buildNotification(targetUserId, articleId, type, title, content));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void notifyNewFollower(Long followedUserId, String followerNickname) {
        if (followedUserId == null) {
            return;
        }
        Notification notification = buildNotification(followedUserId, null,
                TYPE_NEW_FOLLOWER, "新的关注", followerNickname + " 关注了你");
        save(notification);
        pushService.push(notification);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Wrapper added in phase 1.5: the public method returns PageResult,
     * while the query still uses MyBatis-Plus IPage internally.</p>
     */
    @Override
    public PageResult<NotificationVO> unreadAsRead(NotificationQueryParam pageParam) {
        IPage<NotificationVO> __p = unreadAsReadRaw(pageParam);
        return PageResult.of(__p.getRecords(), __p.getTotal(),
                __p.getCurrent(), __p.getSize());
    }

    /**
     * {@inheritDoc}
     *
     * <p>Wrapper added in phase 1.5: the public method returns PageResult,
     * while the query still uses MyBatis-Plus IPage internally.</p>
     */
    @Override
    public PageResult<NotificationVO> getAllNotifications(NotificationQueryParam pageParam) {
        IPage<NotificationVO> __p = getAllNotificationsRaw(pageParam);
        return PageResult.of(__p.getRecords(), __p.getTotal(),
                __p.getCurrent(), __p.getSize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long countUnread(Long userId) {
        if (userId == null) {
            return 0L;
        }
        Long c = baseMapper.selectCount(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<org.example.cmsinteraction.modules.notification.entity.Notification>()
                .eq(org.example.cmsinteraction.modules.notification.entity.Notification::getUserId, userId)
                .eq(org.example.cmsinteraction.modules.notification.entity.Notification::getIsRead, 0));
        return c == null ? 0L : c;
    }
}
