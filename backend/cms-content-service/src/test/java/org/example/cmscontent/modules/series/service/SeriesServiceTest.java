package org.example.cmscontent.modules.series.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.result.Result;
import org.example.cmscontracts.user.UserBriefDTO;
import org.example.cmscontent.client.UserBriefClient;
import org.example.cmscontent.testsupport.MybatisPlusTestSupport;
import org.example.cmscontent.modules.article.dto.ArticleBriefDTO;
import org.example.cmscontent.modules.article.service.ArticleService;
import org.example.cmscontent.modules.series.dto.SeriesCreateParam;
import org.example.cmscontent.modules.series.entity.Series;
import org.example.cmscontent.modules.series.entity.SeriesArticle;
import org.example.cmscontent.modules.series.mapper.SeriesArticleMapper;
import org.example.cmscontent.modules.series.mapper.SeriesMapper;
import org.example.cmscontent.modules.series.service.Impl.SeriesServiceImpl;
import org.example.cmscontent.modules.series.vo.SeriesVO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 文章系列/专栏单元测试
 * <p>
 * 测试 CRUD、文章归属、导航计算、重排序。
 * 手动构造 Service 并通过反射设置 baseMapper。
 * </p>
 *
 * <p>
 * <b>2026-10-24 调整（阶段 1.3 解耦的连带改动）</b>：
 * 系列模块不再直接依赖 {@code ArticleMapper}，改为依赖 {@code ArticleService}，
 * 而且拿到的不是 {@code Article} 实体，而是只含 id/title/authorId/status 的
 * {@code ArticleBriefDTO}。所以 mock 对象、造数据的方法都跟着换了。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class SeriesServiceTest {

    @Mock private SeriesMapper seriesMapper;
    @Mock private SeriesArticleMapper seriesArticleMapper;

    /** 现在是「文章模块的服务接口」，不再是 ArticleMapper */
    @Mock private ArticleService articleService;

    /** 现在是「用户模块的服务接口」，不再是 UserMapper（阶段 1.3b） */
    @Mock private UserBriefClient userBriefClient;

    private SeriesServiceImpl seriesService;

    /**
     * 初始化 MyBatis-Plus TableInfo（纯 Mockito 单测没有 MyBatis 容器；
     * 不初始化时 LambdaQueryWrapper/LambdaUpdateWrapper 会报 "can not find lambda cache"）
     */
    @BeforeAll
    static void initMybatisPlusTableInfo() {
        MybatisPlusTestSupport.init(Series.class, SeriesArticle.class);
    }

    @BeforeEach
    void setUp() {
        seriesService = new SeriesServiceImpl(seriesArticleMapper, articleService, userBriefClient);
        ReflectionTestUtils.setField(seriesService, "baseMapper", seriesMapper);
    }

    // ==================== CRUD ====================

    @Test
    @DisplayName("创建系列：标题空抛异常")
    void shouldRejectEmptyTitle() {
        SeriesCreateParam p = new SeriesCreateParam();
        p.setTitle(""); p.setAuthorId(1L);
        assertThrows(BusinessException.class, () -> seriesService.createSeries(p));
        verify(seriesMapper, never()).insert(any(Series.class));
    }

    @Test
    @DisplayName("创建系列：insert 成功")
    void shouldCreateSeries() {
        SeriesCreateParam p = new SeriesCreateParam();
        p.setTitle("测试"); p.setAuthorId(1L);
        seriesService.createSeries(p);
        verify(seriesMapper).insert(any(Series.class));
    }

    @Test
    @DisplayName("更新系列：id null 抛异常")
    void shouldRejectUpdateNullId() {
        Series s = new Series(); s.setTitle("x");
        assertThrows(BusinessException.class, () -> seriesService.updateSeries(s));
    }

    @Test
    @DisplayName("更新系列：updateById 调用")
    void shouldUpdateSeries() {
        Series s = series(1L, "新名称", 2L);
        seriesService.updateSeries(s);
        verify(seriesMapper).updateById(s);
    }

    @Test
    @DisplayName("删除系列：关联物理删 + 系列逻辑删")
    void shouldDeleteSeries() {
        when(seriesMapper.selectById(1L)).thenReturn(series(1L, "测", 2L));
        seriesService.deleteSeries(1L);
        verify(seriesArticleMapper).delete(any(LambdaQueryWrapper.class));
        verify(seriesMapper).deleteById(1L);
    }

    @Test
    @DisplayName("删除不存在的系列抛异常")
    void shouldRejectDeleteNonExistent() {
        when(seriesMapper.selectById(999L)).thenReturn(null);
        assertThrows(BusinessException.class, () -> seriesService.deleteSeries(999L));
    }

    // ==================== 文章管理 ====================

    @Test
    @DisplayName("添加文章到系列：检查 + 插入 + count+1")
    void shouldAddArticleToSeries() {
        when(seriesMapper.selectById(1L)).thenReturn(series(1L, "S1", 2L));
        when(articleService.getArticleBrief(10L)).thenReturn(articleBrief(10L, "文章10", 1));
        when(seriesArticleMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L);
        // max sort query
        when(seriesArticleMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);

        seriesService.addArticle(1L, 10L);

        verify(seriesArticleMapper).insert((SeriesArticle) any());
        verify(seriesMapper).update(isNull(), any());
    }

    @Test
    @DisplayName("添加不存在的文章抛异常")
    void shouldRejectAddNonExistentArticle() {
        when(seriesMapper.selectById(1L)).thenReturn(series(1L, "S1", 2L));
        // 文章模块返回 null = 文章不存在
        when(articleService.getArticleBrief(999L)).thenReturn(null);

        assertThrows(BusinessException.class, () -> seriesService.addArticle(1L, 999L));
        verify(seriesArticleMapper, never()).insert((SeriesArticle) any());
    }

    @Test
    @DisplayName("重复添加抛异常")
    void shouldRejectDuplicate() {
        when(seriesMapper.selectById(1L)).thenReturn(series(1L, "S1", 2L));
        when(articleService.getArticleBrief(10L)).thenReturn(articleBrief(10L, "文章10", 1));
        when(seriesArticleMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L);

        assertThrows(BusinessException.class, () -> seriesService.addArticle(1L, 10L));
    }

    @Test
    @DisplayName("移除文章：delete + count-1")
    void shouldRemoveArticle() {
        seriesService.removeArticle(1L, 10L);
        verify(seriesArticleMapper).delete(any(LambdaQueryWrapper.class));
        verify(seriesMapper).update(isNull(), any());
    }

    // ==================== 查询 ====================

    @Test
    @DisplayName("按作者查询系列（含昵称）")
    void shouldGetAuthorSeries() {
        when(seriesMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(series(1L, "Spring 实战", 2L)));
        when(userBriefClient.getBriefs("2")).thenReturn(Result.success(List.of(userBrief(2L, "作者"))));

        List<SeriesVO> list = seriesService.getAuthorSeries(2L);

        assertEquals(1, list.size());
        assertEquals("Spring 实战", list.get(0).getTitle());
        assertEquals("作者", list.get(0).getAuthorName());
    }

    @Test
    @DisplayName("查询系列详情（仅返回已发布文章）")
    void shouldGetSeriesDetail() {
        when(seriesMapper.selectById(1L)).thenReturn(series(1L, "S1", 2L));
        when(seriesArticleMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(sa(1L, 10L, 0), sa(1L, 11L, 1)));
        // 10=已发布（应出现），11=草稿（应被过滤）
        // 注意：getSeriesDetail 现在走【批量】接口，所以这里 mock 的是 getArticleBriefs
        when(articleService.getArticleBriefs(anyCollection())).thenReturn(Map.of(
                10L, articleBrief(10L, "已发布", 1),
                11L, articleBrief(11L, "草稿", 0)));
        when(userBriefClient.getBriefs("2")).thenReturn(Result.success(List.of(userBrief(2L, "作者"))));

        SeriesVO vo = seriesService.getSeriesDetail(1L);

        assertEquals(1, vo.getArticles().size(), "草稿不应出现");
        assertEquals("已发布", vo.getArticles().get(0).getTitle());
    }

    @Test
    @DisplayName("查询文章所属系列ID")
    void shouldGetArticleSeriesId() {
        when(seriesArticleMapper.selectOne(any(LambdaQueryWrapper.class)))
                .thenReturn(sa(1L, 10L, 0));
        assertEquals(1L, seriesService.getArticleSeriesId(10L));

        when(seriesArticleMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        assertNull(seriesService.getArticleSeriesId(999L));
    }

    @Test
    @DisplayName("系列导航：第一篇无上一篇，最后一篇无下一篇")
    void shouldGetPrevNextNavigation() {
        when(seriesMapper.selectById(1L)).thenReturn(series(1L, "S1", 2L));
        when(seriesArticleMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(sa(1L, 10L, 0), sa(1L, 11L, 1)));
        // 导航也走【批量】接口
        when(articleService.getArticleBriefs(anyCollection())).thenReturn(Map.of(
                10L, articleBrief(10L, "第一篇", 1),
                11L, articleBrief(11L, "第二篇", 1)));

        SeriesVO.SeriesNav nav = seriesService.getPrevNextArticle(1L, 10L);

        assertNull(nav.getPrev());
        assertNotNull(nav.getNext());
        assertEquals("第二篇", nav.getNext().getTitle());
        assertEquals(2, nav.getTotalCount());
    }

    // ==================== 重排序 ====================

    @Test
    @DisplayName("重排序：按传入顺序 set sort")
    void shouldReorderArticles() {
        seriesService.reorderArticles(1L, List.of(11L, 10L));
        verify(seriesArticleMapper, times(2)).update(isNull(), any());
    }

    // ==================== 辅助 ====================
    private static Series series(Long id, String t, Long aId) {
        Series s = new Series(); s.setId(id); s.setTitle(t);
        s.setAuthorId(aId); s.setArticleCount(2); return s;
    }
    private static SeriesArticle sa(Long sId, Long aId, int sort) {
        SeriesArticle sa = new SeriesArticle();
        sa.setSeriesId(sId); sa.setArticleId(aId); sa.setSort(sort); return sa;
    }

    /** 构造"文章精简信息"，替代原来直接 new 一个 Article 实体 */
    private static ArticleBriefDTO articleBrief(Long id, String title, int status) {
        ArticleBriefDTO b = new ArticleBriefDTO();
        b.setId(id); b.setTitle(title); b.setStatus(status); b.setAuthorId(2L);
        return b;
    }

    /** 构造"用户精简信息"，替代原来直接 new 一个 User 实体 */
    private static UserBriefDTO userBrief(Long id, String nick) {
        UserBriefDTO u = new UserBriefDTO();
        u.setId(id); u.setNickname(nick); u.setUsername(nick);
        return u;
    }
    // ==================== 降级（3D-4b 新增） ====================

    @Test
    @DisplayName("用户域不可用时：系列列表仍返回，作者名为空（降级不抛错）")
    void shouldDegradeWhenUserServiceUnavailable() {
        when(seriesMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(series(1L, "S1", 2L)));
        when(userBriefClient.getBriefs(org.mockito.ArgumentMatchers.anyString()))
                .thenThrow(new RuntimeException("main site down"));

        List<SeriesVO> list = org.junit.jupiter.api.Assertions.assertDoesNotThrow(
                () -> seriesService.getAuthorSeries(2L));

        assertEquals(1, list.size());
        assertEquals("S1", list.get(0).getTitle());
        assertNull(list.get(0).getAuthorName(), "用户域故障时作者名应降级为 null");
    }
}
