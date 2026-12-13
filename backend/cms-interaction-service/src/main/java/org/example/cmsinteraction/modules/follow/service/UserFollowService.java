package org.example.cmsinteraction.modules.follow.service;

import org.example.cmsinteraction.modules.follow.entity.UserFollow;
import org.example.cmsinteraction.modules.user.dto.UserBriefDTO;

import java.util.List;

/**
 * 用户关注服务接口
 * <p>
 * 提供关注/取关/是否已关注/关注列表/粉丝列表等业务操作
 * </p>
 */
public interface UserFollowService {

    /**
     * 关注/取关切换（toggle 模式）
     * <p>
     * 已关注 → 取消关注（删除记录），返回 false<br>
     * 未关注 → 执行关注（插入记录），返回 true
     * </p>
     *
     * @param followerId 关注者（当前登录用户ID）
     * @param followedId 被关注者（作者ID）
     * @return true=已关注，false=已取关
     */
    boolean toggleFollow(Long followerId, Long followedId);

    /**
     * 判断当前用户是否已关注指定作者
     *
     * @param followerId 关注者ID
     * @param followedId 被关注者ID
     * @return true=已关注
     */
    boolean isFollowing(Long followerId, Long followedId);
    // ==================================================================
    // 供 BFF 使用的计数与列表（阶段 1.10 第二批）
    // ==================================================================

    /**
     * 统计某用户关注了多少人
     *
     * @param userId 用户ID
     * @return 关注数（无数据时 0）
     */
    long countFollowing(Long userId);

    /**
     * 统计某用户有多少粉丝
     *
     * @param userId 用户ID
     * @return 粉丝数（无数据时 0）
     */
    long countFollowers(Long userId);

    /**
     * 批量查关注数/粉丝数（阶段 4.6：用户域用户列表用）
     *
     * @param userIds 用户 ID 集合
     * @return [{userId, followingCount, followerCount}]
     */
    java.util.List<org.example.cmsinteraction.modules.follow.dto.FollowCountDTO> batchFollowCounts(java.util.List<Long> userIds);

    /**
     * 某用户关注了谁（只返回被关注者 ID）
     *
     * <h3>为什么单独提供 ID 列表</h3>
     * <p>
     * "关注 Tab"（文章流按已关注作者过滤）只需要 ID 集合做 IN 过滤，
     * 不需要用户昵称/头像。{@link #listFollowing} 会额外批量查用户域，
     * 对"只当过滤条件"的场景是浪费。
     * </p>
     * <p>
     * ⚠️ 这是<b>读路径组合</b>用：由 API/BFF 层调用后，把 ID 列表传给内容域做过滤。
     * 内容域不允许直接读 {@code cms_user_follow}（跨域 SQL）。
     * </p>
     *
     * @param userId 用户ID
     * @return 被关注者 ID 列表（保持关注顺序）；无数据时返回空列表
     */
    List<Long> listFollowingIds(Long userId);
    /**
     * 某用户的关注列表（返回精简用户信息，保持关注顺序）
     *
     * @param userId 用户ID
     * @return 用户精简信息列表；无数据时返回空列表
     */
    List<UserBriefDTO> listFollowing(Long userId);

    /**
     * 某用户的粉丝列表（返回精简用户信息，保持关注顺序）
     *
     * @param userId 用户ID
     * @return 用户精简信息列表；无数据时返回空列表
     */
    List<UserBriefDTO> listFollowers(Long userId);
}