package org.example.cmsinteraction.modules.user.service;

import org.example.cmsadmin.common.result.Result;
import org.example.cmsinteraction.client.UserQueryClient;
import org.example.cmsinteraction.modules.user.dto.UserBriefDTO;
import org.example.cmsinteraction.modules.user.dto.UserEmailProfileDTO;
import org.example.cmsinteraction.modules.user.service.Impl.UserServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * 交互域通过 Feign 读取用户信息的降级测试。
 *
 * <p>用户服务不可用时，评论/关注列表应回退到默认展示，而不是整体 500。
 * 这里用纯 Mockito 验证四类查询的正常返回与异常降级。</p>
 */
@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserQueryClient userQueryClient;

    @InjectMocks
    private UserServiceImpl userService;

    /**
     * 批量查询正常返回时，按 ID 建立 Map。
     */
    @Test
    void getUserBriefsSuccess() {
        UserBriefDTO brief = new UserBriefDTO();
        brief.setId(1L);
        brief.setNickname("nickname");
        when(userQueryClient.briefs("1")).thenReturn(Result.success(List.of(brief)));

        Map<Long, UserBriefDTO> result = userService.getUserBriefs(List.of(1L));

        assertEquals(1, result.size());
        assertEquals("nickname", result.get(1L).getNickname());
    }

    /**
     * 批量查询异常时降级为空 Map。
     */
    @Test
    void getUserBriefsFallbackOnException() {
        when(userQueryClient.briefs(anyString())).thenThrow(new RuntimeException("user-service down"));

        assertTrue(userService.getUserBriefs(List.of(1L, 2L)).isEmpty());
    }

    /**
     * 空/null 入参不调用 Feign。
     */
    @Test
    void getUserBriefsEmptyInput() {
        assertTrue(userService.getUserBriefs(List.of()).isEmpty());
        assertTrue(userService.getUserBriefs(null).isEmpty());
    }

    /**
     * 单条查询正常返回与异常降级。
     */
    @Test
    void getUserBriefSuccessAndFallback() {
        UserBriefDTO brief = new UserBriefDTO();
        brief.setId(1L);
        when(userQueryClient.brief(1L)).thenReturn(Result.success(brief));
        assertEquals(brief, userService.getUserBrief(1L));

        when(userQueryClient.brief(2L)).thenThrow(new RuntimeException("down"));
        assertNull(userService.getUserBrief(2L));
        assertNull(userService.getUserBrief(null));
    }

    /**
     * 邮件画像正常返回与异常降级。
     */
    @Test
    void getEmailProfileSuccessAndFallback() {
        UserEmailProfileDTO profile = new UserEmailProfileDTO();
        profile.setId(1L);
        profile.setEmail("a@example.com");
        when(userQueryClient.emailProfile(1L)).thenReturn(Result.success(profile));
        assertEquals("a@example.com", userService.getEmailProfile(1L).getEmail());

        when(userQueryClient.emailProfile(2L)).thenThrow(new RuntimeException("down"));
        assertNull(userService.getEmailProfile(2L));
        assertNull(userService.getEmailProfile(null));
    }

    /**
     * 分批用户 ID：正常返回、data 为 null、异常三种情况。
     */
    @Test
    void listUserIdsSuccessAndFallbacks() {
        when(userQueryClient.ids(0, 100)).thenReturn(Result.success(List.of(1L, 2L)));
        assertEquals(List.of(1L, 2L), userService.listUserIds(0, 100));

        when(userQueryClient.ids(100, 100)).thenReturn(Result.success(null));
        assertTrue(userService.listUserIds(100, 100).isEmpty());

        when(userQueryClient.ids(anyInt(), anyInt())).thenThrow(new RuntimeException("down"));
        assertTrue(userService.listUserIds(200, 100).isEmpty());
    }
}
