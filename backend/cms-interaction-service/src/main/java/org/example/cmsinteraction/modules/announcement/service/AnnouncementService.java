package org.example.cmsinteraction.modules.announcement.service;

import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsinteraction.modules.announcement.dto.AnnouncementQueryParam;
import org.example.cmsinteraction.modules.announcement.entity.Announcement;

public interface AnnouncementService {

    /**
     * 分页查询
     *
     * @param param 查询参数
     * @return
     */
    PageResult<Announcement> pageAnnouncements(AnnouncementQueryParam param);

    /**
     * 推送到所有用户
     *
     * @param announcementId 公告ID
     */
    void pushToAllUsers(Long announcementId);
    // ==================================================================
    // 管理端 CRUD（阶段 1.5）
    // 摘掉 extends IService 后，控制器不能再调 getById/save/updateById；
    // 这里给的是"公告域的操作"，不是 IService 的复读。
    // ==================================================================

    /**
     * 查单条公告
     *
     * @param id 公告ID
     * @return 公告；不存在返回 null
     */
    Announcement getAnnouncement(Long id);

    /**
     * 新建公告
     *
     * @param announcement 公告
     */
    void createAnnouncement(Announcement announcement);

    /**
     * 修改公告
     *
     * @param announcement 公告
     */
    void updateAnnouncement(Announcement announcement);

    /**
     * 删除公告
     *
     * @param id 公告ID
     */
    void deleteAnnouncement(Long id);

    /**
     * 切换置顶状态（只更新 is_top 一列，不能走整实体更新 —— 否则会触发推送逻辑）
     *
     * @param id 公告ID
     * @return 切换后的置顶值；公告不存在时返回 null
     */
    Integer toggleTop(Long id);

    /**
     * 标记已推送（只更新 is_pushed 一列）
     *
     * @param id 公告ID
     */
    void markPushed(Long id);

    /**
     * 有效公告总数（逻辑删除已排除；供仪表盘统计）
     *
     * @return 公告数
     */
    long countActive();
}
