package org.example.cmscontent.modules.contents.service;

import org.example.cmscommon.web.security.UserPrincipal;
import org.example.cmscontent.modules.contents.mapper.StatisticsMapper;
import org.example.cmscontent.modules.contents.service.Impl.StatisticsServiceImpl;
import org.example.cmscontent.modules.contents.vo.ContentStatsVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 内容统计服务单测（3E-1 迁移时从主站首次补测）
 *
 * <h3>覆盖重点</h3>
 * <p>
 * 这个类只有一条业务分支：按登录角色走"全站统计"还是"作者统计"。
 * 两条路径用的 SQL 完全不同（11 个全站查询 vs 7 个 author_id 过滤查询），
 * 拆服务后如果 role 判断/参数传错，页面数字会"看起来正常但其实是全站数据" ——
 * 所以这里重点断言：每个角色只走自己那组查询，且 userId 原样传入。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class StatisticsServiceImplTest {

    @Mock
    private StatisticsMapper statisticsMapper;

    @InjectMocks
    private StatisticsServiceImpl statisticsService;

    @AfterEach
    void clearAuth() {
        SecurityContextHolder.clearContext();
    }

    // ==================== admin：全站统计 ====================

    @Test
    @DisplayName("admin：走全站统计，只调用全站查询，数值正确映射")
    void adminShouldUseGlobalQueries() {
        setAuth(1L, "admin");
        String today = LocalDate.now().toString();
        when(statisticsMapper.getArticleSummary())
                .thenReturn(Map.<String, Object>of("totalArticles", 25L, "totalViews", 1000L, "avgViews", 40.0));
        when(statisticsMapper.getMonthlyArticleCount()).thenReturn(5L);
        when(statisticsMapper.getLast30DaysTrend())
                .thenReturn(List.<Map<String, Object>>of(Map.<String, Object>of("date", today, "count", 2)));
        when(statisticsMapper.getCategoryStats())
                .thenReturn(List.<Map<String, Object>>of(Map.<String, Object>of("name", "Java", "value", 10)));
        when(statisticsMapper.getTopArticles()).thenReturn(List.<Map<String, Object>>of(
                Map.<String, Object>of("id", 7L, "title", "Vue 3", "views", 120,
                        "categoryName", "前端", "authorName", "test")));
        when(statisticsMapper.getArticleStatusBreakdown())
                .thenReturn(List.<Map<String, Object>>of(Map.<String, Object>of("name", "已发布", "value", 20)));
        when(statisticsMapper.getCategoryAvgViews())
                .thenReturn(List.<Map<String, Object>>of(Map.<String, Object>of("name", "Java", "value", 33)));

        ContentStatsVO vo = statisticsService.getContentStats();

        assertNotNull(vo);
        assertEquals(25L, vo.getTotalArticles());
        assertEquals(1000L, vo.getTotalViews());
        assertEquals(40.0, vo.getAvgViews(), 0.001);
        assertEquals(5L, vo.getMonthlyArticles());
        assertEquals(30, vo.getTrendData().getDates().size(), "近30天趋势必须补齐 30 个日期点");
        assertEquals(today, vo.getTrendData().getDates().get(29));
        assertEquals(2, vo.getTrendData().getCounts().get(29));
        assertEquals("Java", vo.getCategoryData().get(0).getName());
        assertEquals(10, vo.getCategoryData().get(0).getValue());
        assertEquals(7L, vo.getTopArticles().get(0).getId());
        assertEquals("test", vo.getTopArticles().get(0).getAuthorName());
        assertEquals("已发布", vo.getStatusData().get(0).getName());
        assertEquals(33, vo.getCategoryAvgData().get(0).getValue());

        // 关键：admin 不能走作者过滤查询
        verify(statisticsMapper, never()).getEditorArticleSummary(org.mockito.ArgumentMatchers.anyLong());
        verify(statisticsMapper, never()).getEditorLast30DaysTrend(org.mockito.ArgumentMatchers.anyLong());
    }

    // ==================== editor：按作者统计 ====================

    @Test
    @DisplayName("editor：走作者统计，userId 原样传入，且不调用全站查询")
    void editorShouldUseAuthorFilteredQueries() {
        setAuth(2L, "editor");
        String today = LocalDate.now().toString();
        when(statisticsMapper.getEditorArticleSummary(2L))
                .thenReturn(Map.<String, Object>of("totalArticles", 3L, "totalViews", 90L, "avgViews", 30.0));
        when(statisticsMapper.getEditorMonthlyArticleCount(2L)).thenReturn(1L);
        when(statisticsMapper.getEditorLast30DaysTrend(2L))
                .thenReturn(List.<Map<String, Object>>of(Map.<String, Object>of("date", today, "count", 1)));
        when(statisticsMapper.getEditorCategoryStats(2L))
                .thenReturn(List.<Map<String, Object>>of(Map.<String, Object>of("name", "前端", "value", 3)));
        when(statisticsMapper.getEditorTopArticles(2L)).thenReturn(List.<Map<String, Object>>of(
                Map.<String, Object>of("id", 9L, "title", "我的文章", "views", 50,
                        "categoryName", "前端", "authorName", "tester")));
        when(statisticsMapper.getEditorArticleStatusBreakdown(2L))
                .thenReturn(List.<Map<String, Object>>of(Map.<String, Object>of("name", "草稿", "value", 2)));
        when(statisticsMapper.getEditorCategoryAvgViews(2L))
                .thenReturn(List.<Map<String, Object>>of(Map.<String, Object>of("name", "前端", "value", 30)));

        ContentStatsVO vo = statisticsService.getContentStats();

        assertEquals(3L, vo.getTotalArticles());
        assertEquals(90L, vo.getTotalViews());
        assertEquals(30.0, vo.getAvgViews(), 0.001);
        assertEquals(1L, vo.getMonthlyArticles());
        assertEquals(30, vo.getTrendData().getDates().size());
        assertEquals(2, vo.getStatusData().get(0).getValue());

        // 关键：editor 必须按自己的 userId 查询，且不能用全站查询
        verify(statisticsMapper).getEditorArticleSummary(2L);
        verify(statisticsMapper).getEditorTopArticles(2L);
        verify(statisticsMapper, never()).getArticleSummary();
        verify(statisticsMapper, never()).getTopArticles();
    }

    // ==================== 辅助 ====================

    /**
     * 设置 SecurityContext（模拟 header 认证注入的身份）
     *
     * @param id   用户ID
     * @param role 角色：admin / editor
     */
    private static void setAuth(Long id, String role) {
        UserPrincipal principal = new UserPrincipal(id, "user" + id, "", role, null, "nick", 1L,
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + role.toUpperCase())));
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(principal);
        SecurityContext context = mock(SecurityContext.class);
        when(context.getAuthentication()).thenReturn(authentication);
        SecurityContextHolder.setContext(context);
    }
}
