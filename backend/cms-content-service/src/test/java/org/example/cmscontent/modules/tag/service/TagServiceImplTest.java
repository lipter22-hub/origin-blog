package org.example.cmscontent.modules.tag.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.example.cmscontent.modules.tag.dto.TagBriefDTO;
import org.example.cmscontent.modules.tag.entity.ArticleTag;
import org.example.cmscontent.modules.tag.entity.Tag;
import org.example.cmscontent.modules.tag.mapper.ArticleTagMapper;
import org.example.cmscontent.modules.tag.mapper.TagMapper;
import org.example.cmscontent.modules.tag.service.Impl.TagServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 标签服务的「跨模块查询」单元测试
 *
 * <h3>阶段 1.3b 背景</h3>
 * <p>
 * {@code cms_article_tag}（文章-标签关联）和 {@code cms_tag.article_count}（冗余计数）
 * 的读写从文章模块搬到了标签模块。这个测试覆盖搬过来之后对外暴露的查询能力。
 * </p>
 *
 * <h3>为什么这里只测 getTagsByArticleIds</h3>
 * <p>
 * {@code syncArticleTags} 内部调用了 MyBatis-Plus 的 {@code updateBatchById}，
 * 它需要真实的 {@code SqlSessionFactory} 才能执行批量更新，
 * 纯 Mockito 环境下跑不起来（这也是原来那个测试要把 TagService 整个 mock 掉的原因）。
 * 因此这个方法由 {@code ArticleTagServiceTest} 验证"文章模块是否正确委托"，
 * 再加上运行时接口实测（文章列表页能拿到标签名）来保证。
 * </p>
 * <p>
 * <b>这是有意识的取舍，不是漏测 —— 如果将来引入 H2 或 Testcontainers 做集成测试，
 * 应该补一个真实库的用例覆盖批量更新的分支。</b>
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class TagServiceImplTest {

    @Mock private ArticleTagMapper articleTagMapper;
    @Mock private TagMapper tagMapper;

    private TagServiceImpl tagService;

    @BeforeEach
    void setUp() {
        tagService = new TagServiceImpl(articleTagMapper);
        ReflectionTestUtils.setField(tagService, "baseMapper", tagMapper);
    }

    // ==================== getTagsByArticleIds ====================

    @Test
    @DisplayName("批量取标签：按文章分组，只含 id/name")
    void shouldGroupTagsByArticle() {
        // 文章1 有 2 个标签，文章2 有 1 个
        when(articleTagMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(
                at(1L, 10L), at(1L, 11L), at(2L, 11L)));
        when(tagMapper.selectBatchIds(any())).thenReturn(List.of(
                tag(10L, "Java"), tag(11L, "Spring")));

        Map<Long, List<TagBriefDTO>> result =
                tagService.getTagsByArticleIds(List.of(1L, 2L));

        assertEquals(2, result.size());
        assertEquals(2, result.get(1L).size());
        assertEquals("Java", result.get(1L).get(0).getName());
        assertEquals("Spring", result.get(1L).get(1).getName());
        // 文章2 只关联了标签11
        assertEquals(1, result.get(2L).size());
        assertEquals(11L, result.get(2L).get(0).getId());
    }

    @Test
    @DisplayName("批量取标签：入参为空返回空 Map，且不查库")
    void shouldReturnEmptyMapForEmptyInput() {
        assertTrue(tagService.getTagsByArticleIds(List.of()).isEmpty());
        assertTrue(tagService.getTagsByArticleIds(null).isEmpty());

        verifyNoInteractions(articleTagMapper, tagMapper);
    }

    @Test
    @DisplayName("批量取标签：无任何关联时返回空 Map")
    void shouldReturnEmptyMapWhenNoMappings() {
        when(articleTagMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Collections.emptyList());

        assertTrue(tagService.getTagsByArticleIds(List.of(1L)).isEmpty());
        // 没有关联就不该再去查标签表
        verify(tagMapper, never()).selectBatchIds(any());
    }

    @Test
    @DisplayName("批量取标签：标签被删但关联残留时跳过，不返回 name=null 的条目")
    void shouldSkipOrphanMappingWhenTagDeleted() {
        // 关联指向标签 99，但标签表里查不到它（脏数据场景）
        when(articleTagMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(at(1L, 10L), at(1L, 99L)));
        when(tagMapper.selectBatchIds(any())).thenReturn(List.of(tag(10L, "Java")));

        Map<Long, List<TagBriefDTO>> result = tagService.getTagsByArticleIds(List.of(1L));

        assertEquals(1, result.get(1L).size(), "脏关联应被跳过");
        assertEquals("Java", result.get(1L).get(0).getName());
    }

    // ==================== 辅助 ====================
    private static ArticleTag at(Long articleId, Long tagId) {
        ArticleTag a = new ArticleTag();
        a.setArticleId(articleId); a.setTagId(tagId);
        return a;
    }

    private static Tag tag(Long id, String name) {
        Tag t = new Tag();
        t.setId(id); t.setName(name);
        return t;
    }
}
