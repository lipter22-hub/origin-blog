package org.example.cmsinteraction.modules.announcement.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsinteraction.modules.announcement.dto.AnnouncementQueryParam;
import org.example.cmsinteraction.modules.announcement.entity.Announcement;
import org.example.cmsinteraction.modules.announcement.service.AnnouncementService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/announcement")
@RequiredArgsConstructor
public class AnnouncementController {

    private final AnnouncementService announcementService;

    /**
     * 分页查询
     *
     * @param param 查询参数
     * @return
     */
    @GetMapping("/page")
    public Result<PageResult<Announcement>> page(AnnouncementQueryParam param) {
        return Result.success(announcementService.pageAnnouncements(param));
    }

    /**
     * 根据ID查询
     *
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    public Result<Announcement> get(@PathVariable Long id) {
        return Result.success(announcementService.getAnnouncement(id));
    }

    /**
     * 新增
     *
     * @param announcement
     * @return
     */
    @PostMapping
    public Result add(@RequestBody Announcement announcement) {
        announcementService.createAnnouncement(announcement);
        return Result.success();
    }

    /**
     * 修改
     *
     * @param announcement
     * @return
     */
    @PutMapping
    public Result update(@RequestBody Announcement announcement) {
        announcementService.updateAnnouncement(announcement);
        return Result.success();
    }

    /**
     * 删除
     *
     * @param id
     * @return
     */
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Long id) {
        announcementService.deleteAnnouncement(id);
        return Result.success();
    }


    /**
     * 切换公告置顶状态
     * @param id 公告ID
     * @return 切换后的置顶状态
     */
    @PutMapping("/top/{id}")
    public Result toggleTop(@PathVariable Long id) {
        // 只更新 isTop 一列的逻辑已收进 Service（避免整实体更新触发 push）
        Integer newTop = announcementService.toggleTop(id);
        if (newTop == null) {
            return Result.error("公告不存在");
        }
        return Result.success(newTop);
    }

    /**
     * 推送给所有用户 /rabbit实现
     * @param id
     * @return
     */
    @PostMapping("/push/{id}")
    public Result pushToAllUsers(@PathVariable Long id) {
        announcementService.pushToAllUsers(id);
        return Result.success("推送任务已提交");
    }
}
