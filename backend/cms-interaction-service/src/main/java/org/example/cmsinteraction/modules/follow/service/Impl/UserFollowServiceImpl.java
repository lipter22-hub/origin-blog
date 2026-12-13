package org.example.cmsinteraction.modules.follow.service.Impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.example.cmsinteraction.common.config.RabbitMQConfig;
import org.example.cmsinteraction.common.event.EventPublisher;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.example.cmsinteraction.modules.follow.dto.FollowMessage;
import org.example.cmsinteraction.modules.follow.entity.UserFollow;
import org.example.cmsinteraction.modules.follow.mapper.UserFollowMapper;
import org.example.cmsinteraction.modules.follow.service.UserFollowService;
import org.example.cmsinteraction.modules.user.dto.UserBriefDTO;
import org.example.cmsinteraction.modules.user.service.UserService;
import org.example.cmscontracts.event.FollowChangedEvent;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 用户关注服务实现
 * <p>
 * toggle 模式：已关注则取关（delete），未关注则关注（insert）并发送 RabbitMQ 通知
 * </p>
 */
@Service
@RequiredArgsConstructor
public class UserFollowServiceImpl extends ServiceImpl<UserFollowMapper, UserFollow> implements UserFollowService {

    /**
     * 用户模块的服务接口（替代原来直接注入的 UserMapper）。
     * 关注模块只需要关注者的昵称用来发通知，不需要 User 实体里的其他字段。
     */
    private final UserService userService;
    private final RabbitTemplate rabbitTemplate;
    private final EventPublisher eventPublisher;

    /**
     * 关注/取关切换
     * <p>
     * 关注时发送 RabbitMQ 消息 → FollowConsumer 创建 type=7 通知给被关注者。
     * 取关时不发送通知
     * </p>
     *
     * @param followerId 关注者ID
     * @param followedId 被关注者ID
     * @return true=已关注，false=已取关
     */
    @Override
    @Transactional
    public boolean toggleFollow(Long followerId, Long followedId) {
        // 不允许自己关注自己
        if (followerId.equals(followedId)) {
            throw new IllegalArgumentException("不能关注自己");
        }
        Long count = baseMapper.selectCount(
                new LambdaQueryWrapper<UserFollow>()
                        .eq(UserFollow::getFollowerId, followerId)
                        .eq(UserFollow::getFollowedId, followedId));

        if (count > 0) {
            // 已关注 → 取消关注（不发通知）
            baseMapper.delete(
                    new LambdaQueryWrapper<UserFollow>()
                            .eq(UserFollow::getFollowerId, followerId)
                            .eq(UserFollow::getFollowedId, followedId));
            // A1：同一事务写 outbox → 内容域异步删除 followed_author 投影
            publishFollowChanged(followerId, followedId, false);
            return false;
        } else {
            // 未关注 → 执行关注
            UserFollow follow = new UserFollow();
            follow.setFollowerId(followerId);
            follow.setFollowedId(followedId);
            follow.setCreateTime(LocalDateTime.now());
            baseMapper.insert(follow);
            // A1：同一事务写 outbox → 内容域异步写 followed_author 投影
            publishFollowChanged(followerId, followedId, true);

            // 发送关注通知（RabbitMQ 异步）
            UserBriefDTO follower = userService.getUserBrief(followerId);
            if (follower != null) {
                FollowMessage message = new FollowMessage();
                message.setFollowerId(followerId);
                message.setFollowerNickname(follower.getNickname() != null ? follower.getNickname() : follower.getUsername());
                message.setFollowedUserId(followedId);
                rabbitTemplate.convertAndSend(RabbitMQConfig.FOLLOW_EXCHANGE, RabbitMQConfig.FOLLOW_ROUTING_KEY, message);
            }
            return true;
        }
    }

    /**
     * 判断是否已关注
     */
    @Override
    public boolean isFollowing(Long followerId, Long followedId) {
        return baseMapper.selectCount(
                new LambdaQueryWrapper<UserFollow>()
                        .eq(UserFollow::getFollowerId, followerId)
                        .eq(UserFollow::getFollowedId, followedId)) > 0;
    }
    // ==================================================================
    // 供 BFF 使用的计数与列表（阶段 1.10 第二批）
    // ==================================================================

    /**
     * {@inheritDoc}
     */
    @Override
    public long countFollowing(Long userId) {
        if (userId == null) {
            return 0L;
        }
        Long c = baseMapper.selectCount(new LambdaQueryWrapper<UserFollow>()
                .eq(UserFollow::getFollowerId, userId));
        return c != null ? c : 0L;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long countFollowers(Long userId) {
        if (userId == null) {
            return 0L;
        }
        Long c = baseMapper.selectCount(new LambdaQueryWrapper<UserFollow>()
                .eq(UserFollow::getFollowedId, userId));
        return c != null ? c : 0L;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<org.example.cmsinteraction.modules.follow.dto.FollowCountDTO> batchFollowCounts(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyList();
        }
        java.util.Map<Long, org.example.cmsinteraction.modules.follow.dto.FollowCountDTO> map = new java.util.LinkedHashMap<>();
        for (Long id : userIds) {
            if (id != null && !map.containsKey(id)) {
                org.example.cmsinteraction.modules.follow.dto.FollowCountDTO dto =
                        new org.example.cmsinteraction.modules.follow.dto.FollowCountDTO();
                dto.setUserId(id);
                dto.setFollowingCount(0L);
                dto.setFollowerCount(0L);
                map.put(id, dto);
            }
        }
        for (java.util.Map<String, Object> row : baseMapper.countFollowingGroup(userIds)) {
            Object uid = row.get("userId");
            Object cnt = row.get("cnt");
            if (uid != null && cnt != null) {
                org.example.cmsinteraction.modules.follow.dto.FollowCountDTO dto =
                        map.get(((Number) uid).longValue());
                if (dto != null) {
                    dto.setFollowingCount(((Number) cnt).longValue());
                }
            }
        }
        for (java.util.Map<String, Object> row : baseMapper.countFollowersGroup(userIds)) {
            Object uid = row.get("userId");
            Object cnt = row.get("cnt");
            if (uid != null && cnt != null) {
                org.example.cmsinteraction.modules.follow.dto.FollowCountDTO dto =
                        map.get(((Number) uid).longValue());
                if (dto != null) {
                    dto.setFollowerCount(((Number) cnt).longValue());
                }
            }
        }
        return new java.util.ArrayList<>(map.values());
    }

    /**
     * {@inheritDoc}
     *
     * <p>两步：先取关注关系里的对方ID（只查一列），再<b>批量</b>问用户域要精简信息。
     * 改造前是"遍历关注关系逐条 userMapper.selectById" —— N 次查询。</p>
     */
    @Override
    public List<Long> listFollowingIds(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        return baseMapper.selectList(new LambdaQueryWrapper<UserFollow>()
                        .select(UserFollow::getFollowedId)
                        .eq(UserFollow::getFollowerId, userId))
                .stream().map(UserFollow::getFollowedId).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserBriefDTO> listFollowing(Long userId) {
        return listBrief(listFollowingIds(userId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<UserBriefDTO> listFollowers(Long userId) {
        return listBrief(
                baseMapper.selectList(new LambdaQueryWrapper<UserFollow>()
                                .select(UserFollow::getFollowerId)
                                .eq(UserFollow::getFollowedId, userId))
                        .stream().map(UserFollow::getFollowerId).collect(Collectors.toList()));
    }

    /**
     * 按给定顺序把用户ID翻译成精简信息（一次批量查询）
     *
     * @param userIds 用户ID列表
     * @return 精简信息列表（顺序与入参一致，查不到的跳过）
     */
    private List<UserBriefDTO> listBrief(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, UserBriefDTO> briefMap = userService.getUserBriefs(userIds);
        List<UserBriefDTO> result = new ArrayList<>(userIds.size());
        for (Long id : userIds) {
            UserBriefDTO brief = briefMap.get(id);
            if (brief != null) {
                result.add(brief);
            }
        }
        return result;
    }
    /**
     * 发布关注关系变更事件（A1）
     *
     * <p>
     * 与关注/取关的数据库写入在<b>同一事务</b>内（EventPublisher 写 outbox 表），
     * 事务提交后由共享 relay 投递 MQ；内容域消费后维护 followed_author 投影表。
     * </p>
     *
     * @param followerId 关注者ID
     * @param followedId 被关注者ID
     * @param following  true=关注 false=取关
     */
    private void publishFollowChanged(Long followerId, Long followedId, boolean following) {
        FollowChangedEvent event = new FollowChangedEvent(
                followerId, followedId, following, System.currentTimeMillis());
        eventPublisher.publish("FOLLOW_CHANGED",
                RabbitMQConfig.FOLLOW_CHANGED_EXCHANGE,
                RabbitMQConfig.FOLLOW_CHANGED_ROUTING_KEY, event);
    }
}