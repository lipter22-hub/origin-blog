package org.example.cmsinteraction.modules.announcement.service.Impl;

import org.example.cmsadmin.common.result.PageResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.example.cmsinteraction.common.config.RabbitMQConfig;
import org.example.cmsinteraction.modules.announcement.dto.AnnouncementQueryParam;
import org.example.cmsinteraction.modules.announcement.entity.Announcement;
import org.example.cmsinteraction.modules.announcement.mapper.AnnouncementMapper;
import org.example.cmsinteraction.modules.announcement.service.AnnouncementService;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class AnnouncementServiceImpl extends ServiceImpl<AnnouncementMapper, Announcement> implements AnnouncementService {

    private final RabbitTemplate rabbitTemplate;  // 注入

    private IPage<Announcement> pageAnnouncementsRaw(AnnouncementQueryParam param) {
        Page<Announcement> page = new Page<>(param.getPageNum(), param.getPageSize());
        LambdaQueryWrapper<Announcement> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.hasText(param.getTitle()), Announcement::getTitle, param.getTitle())
                .eq(param.getStatus() != null, Announcement::getStatus, param.getStatus())
                .orderByDesc(Announcement::getIsTop)
                .orderByDesc(Announcement::getCreateTime);
        return this.page(page, wrapper);
    }


    // 重写 save 方法，保存后发送消息
    @Override
    @Transactional
    public boolean save(Announcement announcement) {
        boolean saved = super.save(announcement);
        if (saved && announcement.getStatus() == 1 && announcement.getIsPushed() == 0) {
            // 状态启用且未推送，发送消息
            rabbitTemplate.convertAndSend(RabbitMQConfig.ANNOUNCEMENT_EXCHANGE,
                    RabbitMQConfig.ANNOUNCEMENT_ROUTING_KEY,
                    announcement.getId());
        }
        return saved;
    }

    // 重写 update 方法，如果状态变为启用且未推送，则发送消息
    @Override
    @Transactional
    public boolean updateById(Announcement announcement) {
        // 先查询原公告
        Announcement old = getById(announcement.getId());
        boolean updated = super.updateById(announcement);
        if (updated && announcement.getStatus() == 1 && (old.getIsPushed() == 0 || announcement.getIsPushed() == 0)) {
            // 如果更新后状态为启用且未推送（或强制推送），发送消息
            rabbitTemplate.convertAndSend(RabbitMQConfig.ANNOUNCEMENT_EXCHANGE,
                    RabbitMQConfig.ANNOUNCEMENT_ROUTING_KEY,
                    announcement.getId());
        }
        return updated;
    }

    // 手动推送
    @Override
    public void pushToAllUsers(Long announcementId) {
        rabbitTemplate.convertAndSend(RabbitMQConfig.ANNOUNCEMENT_EXCHANGE,
                RabbitMQConfig.ANNOUNCEMENT_ROUTING_KEY,
                announcementId);
    }
    @Override
    public Announcement getAnnouncement(Long id) {
        return getById(id);
    }

    @Override
    public void createAnnouncement(Announcement announcement) {
        save(announcement);
    }

    @Override
    public void updateAnnouncement(Announcement announcement) {
        updateById(announcement);
    }

    @Override
    public void deleteAnnouncement(Long id) {
        removeById(id);
    }

    @Override
    public Integer toggleTop(Long id) {
        Announcement announcement = getById(id);
        if (announcement == null) {
            return null;
        }
        int newTop = announcement.getIsTop() != null && announcement.getIsTop() == 1 ? 0 : 1;
        // 只更新 isTop 一列，避免整实体更新触发推送逻辑
        lambdaUpdate()
                .set(Announcement::getIsTop, newTop)
                .eq(Announcement::getId, id)
                .update();
        return newTop;
    }

    @Override
    public void markPushed(Long id) {
        lambdaUpdate()
                .set(Announcement::getIsPushed, 1)
                .eq(Announcement::getId, id)
                .update();
    }

    /**
     * {@inheritDoc}
     *
     * <p>Wrapper added in phase 1.5: the public method returns PageResult,
     * while the query still uses MyBatis-Plus IPage internally.</p>
     */
    @Override
    public PageResult<Announcement> pageAnnouncements(AnnouncementQueryParam param) {
        IPage<Announcement> __p = pageAnnouncementsRaw(param);
        return PageResult.of(__p.getRecords(), __p.getTotal(),
                __p.getCurrent(), __p.getSize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long countActive() {
        Long c = baseMapper.selectCount(null);
        return c == null ? 0L : c;
    }
}
