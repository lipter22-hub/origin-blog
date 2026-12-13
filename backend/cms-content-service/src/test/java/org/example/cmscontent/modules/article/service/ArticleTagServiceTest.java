package org.example.cmscontent.modules.article.service;

import org.example.cmscontent.modules.article.mapper.ArticleMapper;
import org.example.cmscontent.modules.article.service.Impl.ArticleServiceImpl;
import org.example.cmscontent.modules.article.vo.PublicArticleVO;
import org.example.cmscontent.modules.tag.dto.TagBriefDTO;
import org.example.cmscontent.modules.tag.service.TagService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

/**
 * 文章标签相关行为的单元测试（文章模块这一侧）
 *
 * <h3>阶段 1.3b 之后这个测试测什么</h3>
 * <p>
 * 标签的<b>实际逻辑</b>（删旧关联、批量插新关联、重算 article_count）已经搬到
 * {@code TagServiceImpl}，由 {@code TagServiceImplTest} 覆盖。
 * </p>
 * <p>
 * 本文件只负责验证文章模块这一侧的<b>契约</b>：
 * </p>
 * <ul>
 *   <li>{@code syncArticleTags} / {@code cleanupArticleTags} 确实委托给了标签模块</li>
 *   <li>{@code enrichTags} 从标签模块拿回数据后，能正确回填 VO 的 tags / tagIds</li>
 * </ul>
 * <p>
 * 测试这样分层的好处：文章模块不知道标签表结构，测试也就不需要去 mock 标签的 Mapper。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class ArticleTagServiceTest {

    @Mock private ArticleMapper articleMapper;
    @Mock private TagService tagService;

    private ArticleServiceImpl articleService;
    private final Long articleId = 1L;

    @BeforeEach
    void setUp() {
        // 阶段 1.5：构造器多了 ArticleVersionService（写作流程要打版本快照）
        articleService = new ArticleServiceImpl(
                articleMapper, null, null, null, null, tagService, null, null);
    }

    // ==================== 委托关系 ====================

    @Test
    @DisplayName("syncArticleTags 委托给 TagService，参数原样传递")
    void shouldDelegateSyncToTagService() {
        articleService.syncArticleTags(articleId, List.of(3L, 4L));

        verify(tagService).syncArticleTags(articleId, List.of(3L, 4L));
    }

    @Test
    @DisplayName("cleanupArticleTags 委托给 TagService，且传空列表（表示清空）")
    void shouldDelegateCleanupAsEmptyList() {
        articleService.cleanupArticleTags(articleId);

        verify(tagService).syncArticleTags(articleId, Collections.emptyList());
    }

    // ==================== 标签回填 ====================

    @Test
    @DisplayName("enrichTags：从标签模块取回数据后正确回填 tags / tagIds")
    void shouldEnrichTagsFromTagService() {
        PublicArticleVO v1 = new PublicArticleVO(); v1.setId(1L);
        PublicArticleVO v2 = new PublicArticleVO(); v2.setId(2L);

        // 文章1 有两个标签，文章2 没有
        when(tagService.getTagsByArticleIds(anyCollection())).thenReturn(Map.of(
                1L, List.of(brief(1L, "Java"), brief(2L, "Spring"))));

        articleService.enrichTags(List.of(v1, v2));

        assertEquals(2, v1.getTags().size());
        assertTrue(v1.getTags().contains("Java"));
        assertEquals(List.of(1L, 2L), v1.getTagIds());
        // 没有标签的文章保持 null，不要塞空列表（否则前端会当成"有标签但为空"）
        assertNull(v2.getTags());
        assertNull(v2.getTagIds());
    }

    @Test
    @DisplayName("enrichTags：入参为空或 null 时不访问标签模块")
    void shouldNotTouchTagServiceOnEmptyInput() {
        assertDoesNotThrow(() -> articleService.enrichTags(List.of()));
        assertDoesNotThrow(() -> articleService.enrichTags(null));

        verify(tagService, never()).getTagsByArticleIds(any());
    }

    @Test
    @DisplayName("enrichTags：标签模块返回空 Map 时不报错")
    void shouldHandleEmptyTagMap() {
        PublicArticleVO v1 = new PublicArticleVO(); v1.setId(1L);
        when(tagService.getTagsByArticleIds(anyCollection())).thenReturn(Collections.emptyMap());

        assertDoesNotThrow(() -> articleService.enrichTags(List.of(v1)));
        assertNull(v1.getTags());
    }

    private static TagBriefDTO brief(Long id, String name) {
        TagBriefDTO d = new TagBriefDTO();
        d.setId(id); d.setName(name);
        return d;
    }
}
