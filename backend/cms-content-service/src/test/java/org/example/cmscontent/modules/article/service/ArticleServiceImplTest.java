package org.example.cmscontent.modules.article.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmscontent.modules.article.dto.ArticleBriefDTO;
import org.example.cmscontent.modules.article.dto.ArticleQueryParam;
import org.example.cmscontent.modules.article.dto.PublicArticleQueryParam;
import org.example.cmscontent.modules.article.vo.PublicArticleVO;
import org.example.cmsadmin.common.result.PageResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.example.cmscontent.modules.article.entity.Article;
import org.example.cmscontent.modules.article.entity.ArticleFavorite;
import org.example.cmscontent.modules.article.entity.ArticleLike;
import org.example.cmscontent.modules.article.mapper.ArticleFavoriteMapper;
import org.example.cmscontent.modules.article.mapper.ArticleLikeMapper;
import org.example.cmscontent.modules.article.mapper.ArticleMapper;
import org.example.cmscontent.modules.article.service.Impl.ArticleServiceImpl;
import org.example.cmscontent.modules.article.vo.ArticleVO;
import org.example.cmscontent.config.ContentMqConstants;
import org.example.cmscontent.event.ContentEventPublisher;
import org.example.cmscontracts.event.ArticleReadEvent;
import org.example.cmscommon.web.security.UserPrincipal;
import org.example.cmscontent.modules.tag.entity.Tag;
import org.example.cmscontent.modules.tag.mapper.ArticleTagMapper;
import org.example.cmscontent.modules.tag.mapper.TagMapper;
import org.example.cmscontent.modules.tag.service.TagService;
import org.example.cmscontent.testsupport.MybatisPlusTestSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * ArticleServiceImpl 单元测试
 * <p>覆盖：点赞/收藏切换、标签同步、分页权限、详情获取、热门文章</p>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ArticleServiceImplTest {

    @Mock private ArticleMapper articleMapper;
    @Mock private ArticleLikeMapper articleLikeMapper;
    @Mock private ArticleFavoriteMapper articleFavoriteMapper;
    @Mock private TagService tagService;
    @Mock private ArticleVersionService articleVersionService;
    @Mock private RabbitTemplate rabbitTemplate;
    @Mock private ContentEventPublisher eventPublisher;
    @Mock private ArticleSearchService articleSearchService;

    private ArticleServiceImpl articleService;

    /**
     * 初始化 MyBatis-Plus TableInfo（纯 Mockito 单测没有 MyBatis 容器；
     * 不初始化时 LambdaQueryWrapper 会报 "can not find lambda cache for this entity"）
     */
    @BeforeAll
    static void initMybatisPlusTableInfo() {
        
MybatisPlusTestSupport.init(Article.class);
    }

    @BeforeEach
    void setUp() {
        // 阶段 1.3b：ArticleServiceImpl 不再持有 ArticleTagMapper / TagMapper
        // （标签关联表和标签计数已收口到 TagService）
        articleService = new ArticleServiceImpl(articleMapper, articleLikeMapper,
                articleFavoriteMapper, rabbitTemplate, eventPublisher, tagService,
                articleSearchService, articleVersionService);
        ReflectionTestUtils.setField(articleService, "baseMapper", articleMapper);
    }

    // ==================== 点赞 ====================

    @Test
    @DisplayName("点赞：未登录抛异常")
    void likeArticle_shouldRejectUnauthenticated() {
        clearAuth();
        assertThrows(BusinessException.class, () -> articleService.likeArticle(1L));
    }

    @Test
    @DisplayName("点赞：文章不存在抛异常")
    void likeArticle_shouldRejectNonExistentArticle() {
        mockAuth(2L);
        when(articleMapper.selectById(1L)).thenReturn(null);
        assertThrows(BusinessException.class, () -> articleService.likeArticle(1L));
    }

    @Test
    @DisplayName("点赞：草稿文章不允许点赞，也不产生通知/计数")
    void likeArticle_shouldRejectDraftArticle() {
        mockAuth(1L);
        Article article = article(1L, "草稿", 2L, 0);
        article.setStatus(0);
        when(articleMapper.selectById(1L)).thenReturn(article);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> articleService.likeArticle(1L));
        assertTrue(ex.getMessage().contains("未发布"));
        verify(articleLikeMapper, never()).insert(any(ArticleLike.class));
        verify(articleMapper, never()).update(isNull(), any(LambdaUpdateWrapper.class));
        verify(rabbitTemplate, never()).convertAndSend(anyString(), anyString(), any(Object.class));
    }

    @Test
    @DisplayName("点赞：已下架文章不允许点赞，与收藏接口保持一致")
    void likeArticle_shouldRejectTakenDownArticle() {
        mockAuth(1L);
        Article article = article(1L, "已下架", 2L, 5);
        article.setStatus(2);
        when(articleMapper.selectById(1L)).thenReturn(article);

        assertThrows(BusinessException.class, () -> articleService.likeArticle(1L));
        verify(articleLikeMapper, never()).insert(any(ArticleLike.class));
        verify(articleMapper, never()).update(isNull(), any(LambdaUpdateWrapper.class));
    }

    @Test
    @DisplayName("点赞：首次点赞 → 插入记录 + likes+1")
    void likeArticle_shouldAddLike() {
        mockAuth(1L);
        Article article = article(1L, "测试文章", 2L, 5);
        when(articleMapper.selectById(1L)).thenReturn(article);
        // 实现已从「selectCount 判断再 insert」改为「DELETE 受影响行数判断」：
        // delete 返回 0 = 之前没点过赞 → 本次是点赞
        when(articleLikeMapper.delete(any(LambdaQueryWrapper.class))).thenReturn(0);

        articleService.likeArticle(1L);

        verify(articleLikeMapper).insert(any(ArticleLike.class));
        verify(articleMapper).update(isNull(), any(LambdaUpdateWrapper.class));
    }

    @Test
    @DisplayName("点赞：再次点赞 → 取消 + likes-1")
    void likeArticle_shouldToggleUnlike() {
        mockAuth(1L);
        Article article = article(1L, "测试文章", 2L, 5);
        when(articleMapper.selectById(1L)).thenReturn(article);
        // delete 返回 > 0 = 之前点过赞（行被删掉了）→ 本次是取消
        when(articleLikeMapper.delete(any(LambdaQueryWrapper.class))).thenReturn(1);

        articleService.likeArticle(1L);

        verify(articleLikeMapper, never()).insert(any(ArticleLike.class));
        verify(articleMapper).update(isNull(), any(LambdaUpdateWrapper.class));
    }

    @Test
    @DisplayName("点赞：自己点赞自己的文章不发送通知")
    void likeArticle_shouldNotNotifySelf() {
        mockAuth(1L);
        Article article = article(1L, "测试", 1L, 0);
        when(articleMapper.selectById(1L)).thenReturn(article);
        when(articleLikeMapper.delete(any(LambdaQueryWrapper.class))).thenReturn(0);

        articleService.likeArticle(1L);

        verify(rabbitTemplate, never()).convertAndSend(anyString(), anyString(), any(Object.class));
    }

    // ==================== 并发竞态（check-then-act） ====================
    //
    // 场景：同一个用户对同一篇文章同时发出两个"点赞"请求。
    // 原实现是 selectCount 判断"是否已点赞"再 insert，两步之间可被插队：
    //   两个请求都读到 count=0 → 都去 insert → 唯一约束 uk_article_user 挡住第二个
    //   → 抛出 DuplicateKeyException → 用户拿到 500「系统内部错误」
    // 更糟的是：他点赞其实成功了（另一个请求写入的），看到 500 以为失败，
    // 再点一次会走"取消点赞"分支，把点赞又取消了。
    //
    // 实测证据（真机并发 10 次请求）：
    //   客户端: 500 {"code":500,"msg":"系统内部错误"}
    //   服务端: java.sql.SQLIntegrityConstraintViolationException:
    //           Duplicate entry '4-5' for key 'cms_article_like.uk_article_user'

    @Test
    @DisplayName("并发点赞：唯一约束冲突不能把 500 抛给用户")
    void concurrentLike_shouldNotLeakDuplicateKeyException() {
        mockAuth(1L);
        Article article = article(1L, "测试文章", 2L, 5);
        when(articleMapper.selectById(1L)).thenReturn(article);
        // 模拟并发对手抢先插入了同一行
        when(articleLikeMapper.insert(any(ArticleLike.class)))
                .thenThrow(new DuplicateKeyException("Duplicate entry '1-1' for key 'uk_article_user'"));

        // 原实现：异常直接冒泡 → GlobalExceptionHandler 兜成「系统内部错误」→ 用户看到 500
        // 修复后：识别为并发冲突，抛业务异常（明确的提示），不暴露 500
        BusinessException ex = assertThrows(BusinessException.class,
                () -> articleService.likeArticle(1L));
        assertFalse(ex.getMessage().contains("系统内部错误"),
                "应该给出可理解的提示，而不是「系统内部错误」");
    }

    @Test
    @DisplayName("并发点赞：MySQL 死锁不能把 500 抛给用户")
    void concurrentLike_shouldNotLeakDeadlockException() {
        mockAuth(1L);
        Article article = article(1L, "测试文章", 2L, 5);
        when(articleMapper.selectById(1L)).thenReturn(article);
        // 真机实测到的第二种并发异常：
        //   com.mysql.cj.jdbc.exceptions.MySQLTransactionRollbackException:
        //   Deadlock found when trying to get lock
        // 场景：两个请求都"删自己的行 + 插自己的行 + 更新同一篇文章的 likes"，
        // 加锁顺序交叉就会形成死锁。MySQL 会主动回滚其中一方。
        // 死锁是并发系统的正常现象，无法根除，但绝不能让用户看到 500。
        when(articleLikeMapper.insert(any(ArticleLike.class)))
                .thenThrow(new CannotAcquireLockException("Deadlock found when trying to get lock; try restarting transaction"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> articleService.likeArticle(1L));
        assertFalse(ex.getMessage().contains("系统内部错误"),
                "应该给出「请稍后重试」这类可理解、可行动的提示");
    }

    @Test
    @DisplayName("并发点赞：冲突失败的那个请求不能重复累加 likes 计数")
    void concurrentLike_shouldNotDoubleIncrementCounter() {
        mockAuth(1L);
        Article article = article(1L, "测试文章", 2L, 5);
        when(articleMapper.selectById(1L)).thenReturn(article);
        when(articleLikeMapper.insert(any(ArticleLike.class)))
                .thenThrow(new DuplicateKeyException("Duplicate entry '1-1' for key 'uk_article_user'"));

        try {
            articleService.likeArticle(1L);
        } catch (Exception ignored) {
            // 期望抛异常；重点是检查"有没有多做一次计数更新"
        }

        // 冲突方的 likes+1 必须随事务一起回滚，不能再单独发一条 -1 去"补偿"，
        // 否则计数会被多减一次（实测中计数与真实点赞记录数已经出现偏差）
        verify(articleMapper, never()).update(isNull(), any(LambdaUpdateWrapper.class));
    }

    // ==================== 收藏 ====================

    @Test
    @DisplayName("收藏：未登录抛异常")
    void favoriteArticle_shouldRejectUnauthenticated() {
        clearAuth();
        assertThrows(BusinessException.class, () -> articleService.favoriteArticle(1L));
    }

    @Test
    @DisplayName("收藏：文章不存在抛异常")
    void favoriteArticle_shouldRejectNonExistent() {
        mockAuth(1L);
        when(articleMapper.selectById(1L)).thenReturn(null);
        assertThrows(BusinessException.class, () -> articleService.favoriteArticle(1L));
    }

    @Test
    @DisplayName("收藏：已下架文章抛异常")
    void favoriteArticle_shouldRejectTakenDown() {
        mockAuth(1L);
        Article article = article(1L, "已下架", 2L, 0);
        article.setStatus(2);
        when(articleMapper.selectById(1L)).thenReturn(article);
        assertThrows(BusinessException.class, () -> articleService.favoriteArticle(1L));
    }

    @Test
    @DisplayName("收藏：首次收藏 → true + favorites+1")
    void favoriteArticle_shouldAddFavorite() {
        mockAuth(1L);
        Article article = article(1L, "测试", 2L, 0);
        article.setStatus(1);
        when(articleMapper.selectById(1L)).thenReturn(article);
        // 同样改为 DELETE 返回值判断：0 = 之前没收藏
        when(articleFavoriteMapper.delete(any(LambdaQueryWrapper.class))).thenReturn(0);

        boolean result = articleService.favoriteArticle(1L);

        assertTrue(result);
        verify(articleFavoriteMapper).insert(any(ArticleFavorite.class));
        verify(articleMapper).update(isNull(), any(LambdaUpdateWrapper.class));
    }

    @Test
    @DisplayName("收藏：再次收藏 → false + 取消收藏")
    void favoriteArticle_shouldToggleUnfavorite() {
        mockAuth(1L);
        Article article = article(1L, "测试", 2L, 0);
        article.setStatus(1);
        when(articleMapper.selectById(1L)).thenReturn(article);
        // 1 = 之前已收藏（行被删掉）→ 本次是取消
        when(articleFavoriteMapper.delete(any(LambdaQueryWrapper.class))).thenReturn(1);

        boolean result = articleService.favoriteArticle(1L);

        assertFalse(result);
        verify(articleFavoriteMapper, never()).insert(any(ArticleFavorite.class));
    }

    @Test
    @DisplayName("并发收藏：唯一约束冲突不能把 500 抛给用户")
    void concurrentFavorite_shouldNotLeakDuplicateKeyException() {
        mockAuth(1L);
        Article article = article(1L, "测试", 2L, 0);
        article.setStatus(1);
        when(articleMapper.selectById(1L)).thenReturn(article);
        when(articleFavoriteMapper.insert(any(ArticleFavorite.class)))
                .thenThrow(new DuplicateKeyException("Duplicate entry '1-1' for key 'uk_article_user'"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> articleService.favoriteArticle(1L));
        assertFalse(ex.getMessage().contains("系统内部错误"),
                "应该给出可理解的提示，而不是「系统内部错误」");
    }

    // ==================== 文章详情 ====================

    @Test
    @DisplayName("文章详情：不存在抛异常")
    void getArticle_shouldRejectNonExistent() {
        when(articleMapper.selectArticleDetail(1L)).thenReturn(null);
        assertThrows(BusinessException.class, () -> articleService.getArticle(1L));
    }

    @Test
    @DisplayName("管理端文章详情：存在时返回，不自增阅读量")
    void getArticle_shouldReturnWithoutIncrementingViews() {
        ArticleVO vo = new ArticleVO();
        vo.setId(1L); vo.setTitle("测试");
        when(articleMapper.selectArticleDetail(1L)).thenReturn(vo);

        ArticleVO result = articleService.getArticle(1L);

        assertNotNull(result);
        assertEquals("测试", result.getTitle());
        verify(articleMapper, never()).incrementPublicViews(any());
    }

    // ==================== 热门文章 ====================

    @Test
    @DisplayName("热门文章：返回列表")
    void getHotArticles_shouldReturnList() {
        PublicArticleVO a = new PublicArticleVO(); a.setId(1L); a.setTitle("热门");
        when(articleMapper.selectHotArticles()).thenReturn(List.of(a));

        List<PublicArticleVO> result = articleService.getHotArticles();

        assertEquals(1, result.size());
        assertEquals("热门", result.get(0).getTitle());
    }

    // ==================== 跨模块精简信息（阶段 1.3 / 1.3b） ====================

    @Test
    @DisplayName("getArticleBriefs：批量查询返回 id→精简信息，缺失的 ID 不出现")
    void getArticleBriefs_shouldMapById() {
        Article a1 = article(1L, "第一篇", 7L, 0);
        Article a2 = article(2L, "第二篇", 8L, 0);
        // 请求 1、2、3 三篇，但库里只有 1、2（3 已被删或不存在）
        // 注意：实现用 selectList + .select(4列)，不是 selectBatchIds（后者会查全部列含正文）
        when(articleMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(a1, a2));

        Map<Long, ArticleBriefDTO> result =
                articleService.getArticleBriefs(List.of(1L, 2L, 3L));

        assertEquals(2, result.size());
        assertEquals("第一篇", result.get(1L).getTitle());
        assertEquals(8L, result.get(2L).getAuthorId());
        assertNull(result.get(3L), "不存在的 ID 不应出现在 Map 里");
        // 关键：必须是【一次】批量查询，而不是循环调 selectById
        verify(articleMapper, times(1)).selectList(any(LambdaQueryWrapper.class));
        verify(articleMapper, never()).selectById(any());
    }

    @Test
    @DisplayName("getArticleBriefs：入参为空/null 返回空 Map，且不查库")
    void getArticleBriefs_shouldReturnEmptyMapForEmptyInput() {
        assertTrue(articleService.getArticleBriefs(List.of()).isEmpty());
        assertTrue(articleService.getArticleBriefs(null).isEmpty());

        verify(articleMapper, never()).selectList(any(LambdaQueryWrapper.class));
    }

    // ==================== 辅助方法 ====================

    private void mockAuth(Long userId) {
        mockAuth(userId, "user");
    }

    private void mockAuth(Long userId, String role) {
        UserPrincipal principal = new UserPrincipal(userId, "testuser", "",
                role, null, "tester", 3L,
                Collections.singletonList(new SimpleGrantedAuthority("ROLE_" + role.toUpperCase())));
        Authentication auth = mock(Authentication.class);
        when(auth.getPrincipal()).thenReturn(principal);
        SecurityContext ctx = mock(SecurityContext.class);
        when(ctx.getAuthentication()).thenReturn(auth);
        SecurityContextHolder.setContext(ctx);
    }

    private void clearAuth() {
        SecurityContextHolder.clearContext();
    }

    private Article article(Long id, String title, Long authorId, int likes) {
        Article a = new Article();
        a.setId(id); a.setTitle(title); a.setAuthorId(authorId);
        a.setLikes(likes); a.setStatus(1);
        return a;
    }

    // ==================== 公开列表：作者集合过滤（关注 Tab 的翻译目标） ====================

    @Test
    @DisplayName("公开列表：authorIds 原样透传给 Mapper（内容域不认识 followed）")
    void pagePublicArticles_shouldPassAuthorIdsToMapper() {
        Page<PublicArticleVO> emptyPage = new Page<>(1, 10);
        emptyPage.setRecords(java.util.Collections.emptyList());
        emptyPage.setTotal(0);
        when(articleMapper.selectPublicArticles(any(Page.class), any(PublicArticleQueryParam.class), anyList()))
                .thenReturn(emptyPage);

        PublicArticleQueryParam param = new PublicArticleQueryParam();
        param.setOrderBy("latest");
        List<Long> authorIds = List.of(2L, 3L);

        PageResult<PublicArticleVO> result = articleService.pagePublicArticles(param, authorIds);

        assertEquals(0, result.getTotal());
        verify(articleMapper).selectPublicArticles(any(Page.class), same(param), eq(authorIds));
    }

    @Test
    @DisplayName("公开列表：单参重载不按作者过滤（authorIds=null，普通 Tab 行为不变）")
    void pagePublicArticles_singleArg_shouldPassNullAuthorIds() {
        Page<PublicArticleVO> emptyPage = new Page<>(1, 10);
        emptyPage.setRecords(java.util.Collections.emptyList());
        emptyPage.setTotal(0);
        when(articleMapper.selectPublicArticles(any(Page.class), any(PublicArticleQueryParam.class), isNull()))
                .thenReturn(emptyPage);

        PublicArticleQueryParam param = new PublicArticleQueryParam();
        articleService.pagePublicArticles(param);

        verify(articleMapper).selectPublicArticles(any(Page.class), same(param), isNull());
    }

    // ==================== 公开详情纯读与阅读量旁路 ====================

    @Test
    @DisplayName("公开详情：缓存方法纯读，不自增阅读量、不写阅读事件")
    void getPublicArticle_shouldBePureRead() {
        mockAuth(5L);
        PublicArticleVO vo = new PublicArticleVO();
        vo.setId(1L);
        vo.setTitle("缓存中的文章");
        vo.setViews(10);
        when(articleMapper.selectPublicArticleDetail(1L)).thenReturn(vo);
        when(tagService.getTagsByArticleIds(anyList())).thenReturn(Collections.emptyMap());

        PublicArticleVO result = articleService.getPublicArticle(1L);

        assertSame(vo, result);
        verify(articleMapper, never()).incrementPublicViews(any());
        verify(eventPublisher, never()).publish(anyString(), anyString(), anyString(), any());
    }

    @Test
    @DisplayName("阅读量旁路：每次访问自增并返回最新阅读量，登录用户写阅读事件")
    void recordPublicView_shouldIncrementAndPublishReadEvent() {
        mockAuth(7L);
        when(articleMapper.incrementPublicViews(1L)).thenReturn(1);
        when(articleMapper.selectViews(1L)).thenReturn(12);

        Integer views = articleService.recordPublicView(1L, "文章标题", "/cover.png");

        assertEquals(12, views, "应返回自增后的最新阅读量");
        ArgumentCaptor<ArticleReadEvent> captor = ArgumentCaptor.forClass(ArticleReadEvent.class);
        verify(eventPublisher).publish(
                eq("ARTICLE_READ"),
                eq(ContentMqConstants.ARTICLE_READ_EXCHANGE),
                eq(ContentMqConstants.ARTICLE_READ_ROUTING_KEY),
                captor.capture());
        ArticleReadEvent event = captor.getValue();
        assertEquals(7L, event.getUserId());
        assertEquals(1L, event.getArticleId());
        assertEquals("文章标题", event.getTitle());
        assertEquals("/cover.png", event.getCover());
    }

    @Test
    @DisplayName("阅读量旁路：匿名访问只自增不写阅读事件")
    void recordPublicView_anonymousShouldNotPublishEvent() {
        clearAuth();
        when(articleMapper.incrementPublicViews(1L)).thenReturn(1);
        when(articleMapper.selectViews(1L)).thenReturn(8);

        Integer views = articleService.recordPublicView(1L, "文章标题", null);

        assertEquals(8, views);
        verify(eventPublisher, never()).publish(anyString(), anyString(), anyString(), any());
    }

    @Test
    @DisplayName("阅读量旁路：文章不存在/未发布时返回 null，不查询不写事件")
    void recordPublicView_shouldReturnNullWhenArticleNotPublished() {
        mockAuth(7L);
        when(articleMapper.incrementPublicViews(1L)).thenReturn(0);

        assertNull(articleService.recordPublicView(1L, "已下架", null));

        verify(articleMapper, never()).selectViews(any());
        verify(eventPublisher, never()).publish(anyString(), anyString(), anyString(), any());
    }

    @Test
    @DisplayName("阅读量旁路：阅读事件失败不影响详情主流程，仍返回最新阅读量")
    void recordPublicView_shouldNotFailWhenEventPublishFails() {
        mockAuth(7L);
        when(articleMapper.incrementPublicViews(1L)).thenReturn(1);
        when(articleMapper.selectViews(1L)).thenReturn(9);
        doThrow(new RuntimeException("outbox down"))
                .when(eventPublisher).publish(anyString(), anyString(), anyString(), any());

        Integer views = articleService.recordPublicView(1L, "文章标题", null);

        assertEquals(9, views);
    }
}
