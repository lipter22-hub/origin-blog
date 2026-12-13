package org.example.cmsinteraction.modules.user.service;

import org.example.cmsinteraction.modules.user.dto.UserBriefDTO;
import org.example.cmsinteraction.modules.user.dto.UserEmailProfileDTO;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 用户信息服务（交互域视角，过渡期由主站内部接口提供）。
 *
 * <p>只暴露交互域真正需要的四类能力，避免把 {@code User} 实体带进交互域。
 * 4.4 拆 user-service 后，实现改为指向 user-service 即可。</p>
 */
public interface UserService {

    /**
     * 批量查询用户精简信息
     *
     * @param userIds 用户 ID 集合
     * @return userId → 精简信息
     */
    Map<Long, UserBriefDTO> getUserBriefs(Collection<Long> userIds);

    /**
     * 查询单个用户精简信息
     *
     * @param userId 用户 ID
     * @return 精简信息，查不到返回 null
     */
    UserBriefDTO getUserBrief(Long userId);

    /**
     * 查询邮件通知画像
     *
     * @param userId 用户 ID
     * @return 邮件画像，查不到返回 null
     */
    UserEmailProfileDTO getEmailProfile(Long userId);

    /**
     * 分批查询用户 ID（公告广播）
     *
     * @param offset 偏移
     * @param size   数量
     * @return 用户 ID 列表
     */
    List<Long> listUserIds(int offset, int size);
}
