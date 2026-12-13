package org.example.cmsinteraction.modules.announcement.consumer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsinteraction.common.config.RabbitMQConfig;
import org.example.cmsinteraction.modules.announcement.entity.Announcement;
import org.example.cmsinteraction.modules.announcement.service.AnnouncementService;
import org.example.cmsinteraction.modules.notification.service.NotificationService;
import org.example.cmsinteraction.modules.user.service.UserService;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "cms.interaction.consumers-enabled", havingValue = "true")
public class AnnouncementConsumer {

    private final AnnouncementService announcementService;
    private final NotificationService notificationService;

    /**
     * 用户模块的服务接口。
     * <p>
     * 这里【不再】直接注入 {@code UserMapper}。原本第 43 行是
     * {@code userMapper.selectUserIdsPage(offset, pageSize)} —— 公告模块为了
     * "遍历全站用户"直接读了 {@code cms_user} 表，还依赖了一条 Mapper 里的
     * 自定义 SQL（那条 SQL 旁边还留着一行被注释掉的 {@code @Select}）。
     * 改成调 {@code userService.listUserIds(...)} 后，用户的表结构、
     * 分页方式、过滤条件（比如软删除）都由用户模块决定。
     * </p>
     */
    private final UserService userService;

    @RabbitListener(queues = RabbitMQConfig.ANNOUNCEMENT_QUEUE, containerFactory = "rabbitListenerContainerFactory")
    @Transactional
    public void handleAnnouncement(Long announcementId) {
        log.info("收到公告推送消息，公告ID：{}", announcementId);
        Announcement announcement = announcementService.getAnnouncement(announcementId);
        if (announcement == null || announcement.getIsPushed() == 1) {
            log.info("公告不存在或已推送，跳过");
            return;
        }

        // 分页查询所有用户ID
        int pageSize = 1000;
        int offset = 0;
            List<Long> userIds;
        do {
            userIds = userService.listUserIds(offset, pageSize);
            if (userIds.isEmpty()) break;

            // 阶段 1.5：不再自己拼 Notification 行（type=1 / isRead=0 / likeCount=0），
            // 只告诉通知域"给这批人发这条公告"
            notificationService.notifyAnnouncement(userIds, announcement.getTitle(), announcement.getContent());
            offset += pageSize;
        } while (userIds.size() == pageSize);

        // 只更新推送标记一列
        announcementService.markPushed(announcementId);
        log.info("公告推送完成，ID：{}", announcementId);
    }
}