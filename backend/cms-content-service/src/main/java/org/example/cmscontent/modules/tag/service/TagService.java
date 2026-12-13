package org.example.cmscontent.modules.tag.service;

import org.example.cmscontent.modules.tag.dto.TagBriefDTO;
import org.example.cmscontent.modules.tag.dto.TagUsageDTO;
import org.example.cmscontent.modules.tag.entity.Tag;
import org.example.cmscontent.modules.tag.vo.TagVO;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface TagService {

    /** 获取热门标签（按文章数排序，可选分类筛选） */
    List<TagVO> getHotTags(int limit, Long categoryId);

    /**
     * 获取全部标签（供 Write 页面标签选择器）
     *
     * <p>阶段 1.5：取代 {@code PublicTagController} 直接调 {@code tagService.list()}
     * （那是 {@code IService} 继承来的万能方法，返回实体）。</p>
     *
     * @return 标签展示列表（按名称升序）
     */
    List<TagVO> getAllTags();


    // ==================================================================
    // 以下是「供其他模块调用」的接口（阶段 1.3b 新增）
    //
    // 背景：文章模块以前直接 import TagMapper / ArticleTagMapper，
    // 自己查 cms_article_tag 关联表、自己算 cms_tag.article_count。
    // 这两张表归标签域所有，读写都收口到这里。
    //
    // 特别注意「标签文章数」是冗余字段：它的维护规则（怎么加减、什么时候重算）
    // 只应该存在于一个地方，否则迟早会算错。
    // ==================================================================

    /**
     * 批量查询多篇文章各自的标签（供文章列表一次性回填标签，避免 N+1）
     *
     * @param articleIds 文章ID集合，允许为空
     * @return 文章ID → 该文章的标签列表（只含 id/name）；
     *         入参为空时返回空 Map；没有标签的文章不会出现在 Map 里
     */
    Map<Long, List<TagBriefDTO>> getTagsByArticleIds(Collection<Long> articleIds);

    /**
     * 全量同步一篇文章的标签关联，并重新计算受影响标签的文章数
     *
     * <p>
     * 原实现位于 {@code ArticleServiceImpl.syncArticleTags}，逻辑一字未改：
     * 先记下旧标签 → 删旧关联 → 批量插新关联 → 对"旧标签 ∪ 新标签"重算 article_count。
     * </p>
     *
     * <p>空列表表示清空该文章的标签（等价于 {@code cleanupArticleTags}）。</p>
     *
     * @param articleId 文章ID
     * @param tagIds    标签ID列表；null 按空列表处理
     */
    void syncArticleTags(Long articleId, List<Long> tagIds);

    /**
     * 统计一批文章里各标签的使用次数（按次数倒序）
     *
     * <p>
     * 阶段 1.4：AI 助手做「我的标签统计」时，以前自己查
     * {@code cms_article_tag} 关联表 + {@code cms_tag} 表再在内存里 GROUP BY。
     * 现在这个聚合交给标签域做 —— 关联表本来就归它管。
     * </p>
     *
     * <p>
     * 排序也在实现里做（按次数倒序），因为"怎么排"属于统计口径的一部分，
     * 不该让每个调用方各写一遍。
     * </p>
     *
     * @param articleIds 文章ID集合，允许为空
     * @return 标签使用次数列表（已按 count 倒序）；无数据时返回空列表（不返回 null）
     */
    List<TagUsageDTO> countTagUsage(Collection<Long> articleIds);
}
