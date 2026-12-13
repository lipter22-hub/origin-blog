package org.example.cmsadmin.modules.ai.tool;

import org.example.cmsadmin.integration.content.ContentGateway;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.example.cmsadmin.modules.article.dto.ArticleStatRowDTO;
import org.example.cmsadmin.modules.article.dto.ArticleStatsQuery;
import org.example.cmsadmin.integration.interaction.InteractionGateway;
import org.example.cmsadmin.modules.tag.dto.TagUsageDTO;
import org.example.cmsadmin.integration.user.UserDomainGateway;
import org.example.cmscommon.web.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

/**
 * CmsTools 单元测试 — Mockito 纯单元测试，不依赖数据库 / Milvus / 大模型
 * <p>
 * 覆盖 AI 助手 Function Calling 的工具方法返回值结构。
 * 这些方法返回的 JSON 会被直接塞进大模型上下文，结构错一个字模型就读不懂。
 * </p>
 *
 * <h3>阶段 1.4 之后这个测试的两点变化</h3>
 * <ol>
 *   <li><b>mock 的对象从 Mapper 变成 Service</b>：
 *       以前要 mock {@code ArticleMapper/CategoryMapper/TagMapper/
 *       ArticleTagMapper/SeriesMapper/UserMapper} 六个 Mapper；
 *       现在只 mock 六个 Service 接口。测试本身就在证明边界收敛了。</li>
 *   <li><b>不再需要伪造 MyBatis 的 TableInfo 缓存</b>：
 *       以前工具方法里拼 {@code LambdaQueryWrapper<Article>}，
 *       纯 Mockito 环境没有 Spring 上下文 → 会抛
 *       "can not find lambda cache for this entity"，只能手动
 *       {@code TableInfoHelper.initTableInfo(...)} 注册实体。
 *       现在代码里没有 wrapper 了，这段 hack 一并删除。</li>
 * </ol>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CmsToolsTest {

    /** 测试里伪造的当前登录用户ID，与 setUp 中的 UserPrincipal 一致 */
    private static final Long TEST_USER_ID = 9L;

    @Mock private ContentGateway contentGateway;
    @Mock private InteractionGateway interactionGateway;
    @Mock private UserDomainGateway userDomainGateway;

    private CmsTools cmsTools;

    @BeforeEach
    void setUp() {
        cmsTools = new CmsTools(contentGateway, interactionGateway, userDomainGateway);
        // 工具方法内部用 SecurityContextHolder 取当前用户，这里打桩成 userId=9，
        // 否则 getCategoryDistribution / getTagStats 等会直接返回 {"error":"请先登录"}
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(new UserPrincipal(
                        TEST_USER_ID, "tester", "pwd", "user", null, "测试用户", 2L, List.of()), null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ==================== 依赖清单（结构性断言） ====================

    @Test
    @DisplayName("依赖清单：只依赖 Service 接口，不含任何 Mapper")
    void shouldNotDependOnAnyMapper() {
        for (Field field : CmsTools.class.getDeclaredFields()) {
            assertFalse(field.getType().getSimpleName().contains("Mapper"),
                    "CmsTools 不应依赖 Mapper：" + field.getName() + " 类型 = " + field.getType().getSimpleName());
        }
    }

    // ==================== 分类分布 ====================

    @Test
    @DisplayName("分类分布：按数量倒序，且 '数量' 字段能被正确读出")
    void categoryDistributionShouldSortByCountDesc() {
        // 6 篇文章：3 篇属于分类100、2 篇属于分类200、1 篇未分类
        when(contentGateway.queryArticleStats(any(ArticleStatsQuery.class))).thenReturn(List.of(
                row(1L, 100L), row(2L, 100L), row(3L, 100L),
                row(4L, 200L), row(5L, 200L),
                row(6L, null)));
        when(contentGateway.getCategoryNames(any()))
                .thenReturn(Map.of(100L, "后端开发", 200L, "前端开发"));

        String json = cmsTools.getCategoryDistribution();
        JSONArray items = JSON.parseArray(json);

        assertEquals(3, items.size(), "3 个分类（含未分类）");

        // 【核心断言】第一个元素必须带 "数量" 字段。
        // 修复前 Map 里写的是 "数量"，排序却读 "count" → get 返回 null → 拆箱 NPE
        JSONObject first = items.getJSONObject(0);
        assertNotNull(first.get("数量"), "返回项必须包含 '数量' 字段，且不能被排序逻辑吃掉");

        // 倒序：后端开发 3 篇 > 前端开发 2 篇 > 未分类 1 篇
        assertEquals("后端开发", first.getString("分类"));
        assertEquals(3, first.getIntValue("数量"));
        assertEquals("前端开发", items.getJSONObject(1).getString("分类"));
        assertEquals(2, items.getJSONObject(1).getIntValue("数量"));
        assertEquals("未分类", items.getJSONObject(2).getString("分类"));
        assertEquals(1, items.getJSONObject(2).getIntValue("数量"));
    }

    // ==================== 标签统计 ====================

    @Test
    @DisplayName("标签统计：直接使用标签域返回的排序结果")
    void tagStatsShouldUseTagDomainOrdering() {
        when(contentGateway.getArticleIdsByAuthor(TEST_USER_ID)).thenReturn(List.of(1L, 2L));
        // 聚合 + 排序都由标签域负责，CmsTools 只做 JSON 转换
        when(contentGateway.countTagUsage(any())).thenReturn(List.of(
                new TagUsageDTO("Spring Boot", 2),
                new TagUsageDTO("Redis", 1)));

        String json = cmsTools.getTagStats();
        JSONArray items = JSON.parseArray(json);

        assertEquals(2, items.size());
        JSONObject first = items.getJSONObject(0);
        assertNotNull(first.get("数量"), "返回项必须包含 '数量' 字段");
        assertEquals("Spring Boot", first.getString("标签"));
        assertEquals(2, first.getIntValue("数量"));
        assertEquals("Redis", items.getJSONObject(1).getString("标签"));
    }

    @Test
    @DisplayName("标签统计：没有文章时直接返回空数组，不去查标签")
    void tagStatsShouldShortCircuitWhenNoArticles() {
        when(contentGateway.getArticleIdsByAuthor(TEST_USER_ID)).thenReturn(List.of());

        assertEquals("[]", cmsTools.getTagStats());
    }

    // ==================== 热门文章（空值防护） ====================

    @Test
    @DisplayName("热门文章：views / likes 为 NULL 时不能抛 NPE")
    void hotArticlesShouldSurviveNullCounters() {
        ArticleStatRowDTO a = row(1L, null);
        a.setTitle("新文章");
        a.setViews(null);   // 老数据 counter 为 NULL，Map.of() 遇到 null value 会抛 NPE
        a.setLikes(null);
        when(contentGateway.queryArticleStats(any(ArticleStatsQuery.class))).thenReturn(List.of(a));

        String json = cmsTools.getHotArticles();
        JSONArray items = JSON.parseArray(json);

        assertEquals(1, items.size());
        assertEquals(0, items.getJSONObject(0).getIntValue("阅读量"));
        assertEquals(0, items.getJSONObject(0).getIntValue("点赞数"));
    }

    // ==================== 最新文章（空值防护） ====================

    @Test
    @DisplayName("最新文章：publish_time 为 NULL 时不能抛 NPE")
    void recentArticlesShouldSurviveNullPublishTime() {
        // cms_article.publish_time 在 DDL 里是 NULL 允许的（IS_NULLABLE=YES）：
        // 定时发布的文章在被 ScheduledPublishTask 扫到之前，status 仍为 0 且 publish_time 为 NULL；
        // 而"下架后又改回已发布"的路径不会重新写 publish_time，也会留下 NULL。
        // 原实现直接 a.getPublishTime().toString() → NPE。
        ArticleStatRowDTO a = row(1L, null);
        a.setTitle("刚发布但时间为空");
        a.setPublishTime(null);
        when(contentGateway.queryArticleStats(any(ArticleStatsQuery.class))).thenReturn(List.of(a));

        String json = cmsTools.getRecentArticles();
        JSONArray items = JSON.parseArray(json);

        assertEquals(1, items.size());
        assertNotNull(items.getJSONObject(0).get("时间"), "时间字段必须存在，不能因 NULL 把整个工具调用打崩");
    }

    // ==================== 造数据的小工具 ====================

    /**
     * 造一个"统计行"
     *
     * @param id         文章ID
     * @param categoryId 分类ID（null=未分类）
     * @return 统计行 DTO
     */
    private ArticleStatRowDTO row(Long id, Long categoryId) {
        ArticleStatRowDTO row = new ArticleStatRowDTO();
        row.setId(id);
        row.setTitle("文章" + id);
        row.setCategoryId(categoryId);
        return row;
    }
}
