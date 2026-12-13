package org.example.cmscontent.internal.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmscontent.modules.article.service.ArticleService;
import org.example.cmscontent.modules.article.vo.PublicArticleVO;
import org.example.cmscontent.modules.category.service.CategoryService;
import org.example.cmscontent.modules.category.vo.CategoryVO;
import org.example.cmscontent.modules.tag.dto.TagUsageDTO;
import org.example.cmscontent.modules.tag.service.TagService;
import org.example.cmscontent.modules.tag.vo.TagVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 内容域内部标签/分类接口（3F-1）
 *
 * <p>标签、分类在 3B/3C 已迁入内容域；公开读路径的 BFF 与 AI Function Calling 在这里取数。</p>
 */
@RestController
@RequestMapping("/internal/content")
@RequiredArgsConstructor
public class InternalTagCategoryController {

    private final TagService tagService;
    private final CategoryService categoryService;
    private final ArticleService articleService;

    /**
     * 全部标签
     *
     * @return 标签列表
     */
    @GetMapping("/tags")
    public Result<List<TagVO>> getAllTags() {
        return Result.success(tagService.getAllTags());
    }

    /**
     * 热门标签
     *
     * @param limit      数量
     * @param categoryId 分类ID（可选）
     * @return 热门标签
     */
    @GetMapping("/tags/hot")
    public Result<List<TagVO>> getHotTags(@RequestParam int limit,
                                          @RequestParam(required = false) Long categoryId) {
        return Result.success(tagService.getHotTags(limit, categoryId));
    }

    /**
     * 按标签分页文章
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param tagId    标签ID
     * @return 公开文章分页
     */
    @GetMapping("/tags/articles")
    public Result<PageResult<PublicArticleVO>> pageByTag(@RequestParam int pageNum,
                                                         @RequestParam int pageSize,
                                                         @RequestParam Long tagId) {
        return Result.success(articleService.pageByTag(pageNum, pageSize, tagId));
    }

    /**
     * 批量补标签（跨服务后必须用返回值替换调用方列表）
     *
     * @param vos 文章公开 VO 列表
     * @return 已补标签的列表
     */
    @PostMapping("/tags/enrich")
    public Result<List<PublicArticleVO>> enrichTags(@RequestBody List<PublicArticleVO> vos) {
        articleService.enrichTags(vos);
        return Result.success(vos);
    }

    /**
     * 标签使用统计（AI Function Calling 用）
     *
     * @param articleIds 文章ID集合
     * @return 标签使用统计
     */
    @PostMapping("/tags/usage")
    public Result<List<TagUsageDTO>> countTagUsage(@RequestBody Collection<Long> articleIds) {
        return Result.success(tagService.countTagUsage(articleIds));
    }

    /**
     * 分类列表
     *
     * @return 分类列表
     */
    @GetMapping("/categories")
    public Result<List<CategoryVO>> getCategoryList() {
        return Result.success(categoryService.getCategoryList());
    }

    /**
     * 批量分类名
     *
     * @param categoryIds 分类ID集合
     * @return id → 分类名
     */
    @PostMapping("/categories/names")
    public Result<Map<Long, String>> getCategoryNames(@RequestBody Collection<Long> categoryIds) {
        return Result.success(categoryService.getCategoryNames(categoryIds));
    }
}
