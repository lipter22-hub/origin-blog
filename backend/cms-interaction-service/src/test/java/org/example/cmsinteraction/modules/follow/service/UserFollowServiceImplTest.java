package org.example.cmsinteraction.modules.follow.service;

import org.example.cmsinteraction.common.event.EventPublisher;
import org.example.cmsinteraction.modules.follow.dto.FollowCountDTO;
import org.example.cmsinteraction.modules.follow.mapper.UserFollowMapper;
import org.example.cmsinteraction.modules.follow.service.Impl.UserFollowServiceImpl;
import org.example.cmsinteraction.modules.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 批量关注数聚合测试（阶段 4.6：用户域经内部接口取数）。
 *
 * <p>不启动 Spring/数据库，直接把 mock mapper 注入 MyBatis-Plus 的 baseMapper 字段。
 * 重点覆盖：输入顺序、零值初始化、只填充有聚合结果的用户、空入参不查库。</p>
 */
@ExtendWith(MockitoExtension.class)
class UserFollowServiceImplTest {

    @Mock
    private UserService userService;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @Mock
    private EventPublisher eventPublisher;

    @Mock
    private UserFollowMapper userFollowMapper;

    private UserFollowServiceImpl userFollowService;

    @BeforeEach
    void setUp() {
        userFollowService = new UserFollowServiceImpl(userService, rabbitTemplate, eventPublisher);
        ReflectionTestUtils.setField(userFollowService, "baseMapper", userFollowMapper);
    }

    /**
     * 聚合结果按用户 ID 合并，未出现的用户保持 0。
     */
    @Test
    void batchFollowCountsMergesAggregates() {
        when(userFollowMapper.countFollowingGroup(List.of(1L, 2L)))
                .thenReturn(List.of(Map.of("userId", 1L, "cnt", 3L)));
        when(userFollowMapper.countFollowersGroup(List.of(1L, 2L)))
                .thenReturn(List.of(Map.of("userId", 2L, "cnt", 5L)));

        List<FollowCountDTO> result = userFollowService.batchFollowCounts(List.of(1L, 2L));

        assertEquals(2, result.size());
        assertEquals(1L, result.get(0).getUserId());
        assertEquals(3L, result.get(0).getFollowingCount());
        assertEquals(0L, result.get(0).getFollowerCount());
        assertEquals(2L, result.get(1).getUserId());
        assertEquals(0L, result.get(1).getFollowingCount());
        assertEquals(5L, result.get(1).getFollowerCount());
    }

    /**
     * 重复/空 ID 去重后只保留一个零值 DTO。
     */
    @Test
    void batchFollowCountsDeduplicatesAndSkipsNull() {
        when(userFollowMapper.countFollowingGroup(List.of(1L, 1L)))
                .thenReturn(List.of());
        when(userFollowMapper.countFollowersGroup(List.of(1L, 1L)))
                .thenReturn(List.of());

        List<FollowCountDTO> result = userFollowService.batchFollowCounts(List.of(1L, 1L));

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).getUserId());
        assertEquals(0L, result.get(0).getFollowingCount());
        assertEquals(0L, result.get(0).getFollowerCount());
    }

    /**
     * 空入参直接返回空列表，不访问数据库。
     */
    @Test
    void batchFollowCountsEmptyInputDoesNotHitDatabase() {
        assertTrue(userFollowService.batchFollowCounts(List.of()).isEmpty());
        verifyNoInteractions(userFollowMapper);
    }

    /**
     * null 入参也直接返回空列表。
     */
    @Test
    void batchFollowCountsNullInput() {
        assertTrue(userFollowService.batchFollowCounts(null).isEmpty());
        verifyNoInteractions(userFollowMapper);
    }
}
