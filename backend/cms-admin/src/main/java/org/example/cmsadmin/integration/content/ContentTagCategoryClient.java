package org.example.cmsadmin.integration.content;

import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.modules.article.vo.PublicArticleVO;
import org.example.cmsadmin.modules.category.vo.CategoryVO;
import org.example.cmsadmin.modules.tag.dto.TagUsageDTO;
import org.example.cmsadmin.modules.tag.vo.TagVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 内容域标签/分类内部 API（3F-2，Feign）
 *
 * <p>对应内容域 {@code InternalTagCategoryController}。</p>
 */
@FeignClient(name = "cms-content-service", contextId = "contentTagCategoryClient")
public interface ContentTagCategoryClient {

    /**
     * 全部标签
     *
     * @return 标签列表
     */
    @GetMapping("/internal/content/tags")
    Result<List<TagVO>> getAllTags();

    /**
     * 热门标签
     *
     * @param limit      数量
     * @param categoryId 分类ID（可空）
     * @return 热门标签
     */
    @GetMapping("/internal/content/tags/hot")
    Result<List<TagVO>> getHotTags(@RequestParam("limit") int limit,
                                   @RequestParam(value = "categoryId", required = false) Long categoryId);

    /**
     * 按标签分页文章
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param tagId    标签ID
     * @return 分页
     */
    @GetMapping("/internal/content/tags/articles")
    Result<PageResult<PublicArticleVO>> pageByTag(@RequestParam("pageNum") int pageNum,
                                                  @RequestParam("pageSize") int pageSize,
                                                  @RequestParam("tagId") Long tagId);

    /**
     * 批量补标签（返回值必须替换调用方列表）
     *
     * @param vos 文章列表
     * @return 补标签后的列表
     */
    @PostMapping("/internal/content/tags/enrich")
    Result<List<PublicArticleVO>> enrichTags(@RequestBody List<PublicArticleVO> vos);

    /**
     * 标签使用统计
     *
     * @param articleIds 文章ID集合
     * @return 统计
     */
    @PostMapping("/internal/content/tags/usage")
    Result<List<TagUsageDTO>> countTagUsage(@RequestBody Collection<Long> articleIds);

    /**
     * 分类列表
     *
     * @return 分类列表
     */
    @GetMapping("/internal/content/categories")
    Result<List<CategoryVO>> getCategoryList();

    /**
     * 批量分类名
     *
     * @param categoryIds 分类ID集合
     * @return id → 分类名
     */
    @PostMapping("/internal/content/categories/names")
    Result<Map<Long, String>> getCategoryNames(@RequestBody Collection<Long> categoryIds);
}
