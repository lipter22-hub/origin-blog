package org.example.cmsinteraction.modules.user.service.Impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsinteraction.client.UserQueryClient;
import org.example.cmsinteraction.modules.user.dto.UserBriefDTO;
import org.example.cmsinteraction.modules.user.dto.UserEmailProfileDTO;
import org.example.cmsinteraction.modules.user.service.UserService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 用户信息服务实现：过渡期通过 Feign 调主站内部接口。
 *
 * <p>查询失败时降级：批量昵称返回空 Map / 单条返回 null，
 * 让评论、关注等展示逻辑回退到默认文案，而不是整个接口 500。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserQueryClient userQueryClient;

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Long, UserBriefDTO> getUserBriefs(Collection<Long> userIds) {
        Map<Long, UserBriefDTO> result = new HashMap<>();
        if (userIds == null || userIds.isEmpty()) {
            return result;
        }
        List<Long> ids = userIds.stream().filter(Objects::nonNull).distinct().limit(200).collect(Collectors.toList());
        if (ids.isEmpty()) {
            return result;
        }
        try {
            Result<List<UserBriefDTO>> resp = userQueryClient.briefs(
                    ids.stream().map(String::valueOf).collect(Collectors.joining(",")));
            if (resp != null && resp.getData() != null) {
                for (UserBriefDTO brief : resp.getData()) {
                    if (brief != null && brief.getId() != null) {
                        result.put(brief.getId(), brief);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("查询用户精简信息失败（降级为空）: ids={}", ids, e);
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserBriefDTO getUserBrief(Long userId) {
        if (userId == null) {
            return null;
        }
        try {
            Result<UserBriefDTO> resp = userQueryClient.brief(userId);
            return resp == null ? null : resp.getData();
        } catch (Exception e) {
            log.warn("查询用户精简信息失败: userId={}", userId, e);
            return null;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserEmailProfileDTO getEmailProfile(Long userId) {
        if (userId == null) {
            return null;
        }
        try {
            Result<UserEmailProfileDTO> resp = userQueryClient.emailProfile(userId);
            return resp == null ? null : resp.getData();
        } catch (Exception e) {
            log.warn("查询邮件画像失败: userId={}", userId, e);
            return null;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> listUserIds(int offset, int size) {
        try {
            Result<List<Long>> resp = userQueryClient.ids(offset, size);
            return resp == null || resp.getData() == null ? new ArrayList<>() : resp.getData();
        } catch (Exception e) {
            log.warn("分批查询用户ID失败: offset={}, size={}", offset, size, e);
            return new ArrayList<>();
        }
    }
}
