package org.example.cmsadmin.modules.api.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.integration.content.ContentGateway;
import org.example.cmsadmin.modules.article.vo.PublicArticleVO;
import org.example.cmsadmin.modules.tag.vo.TagVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 用户端标签公开 API
 */
@RestController
@RequestMapping("/public/tags")
@RequiredArgsConstructor
public class PublicTagController {

    /** 3F-3：内容域调用适配层 */
    private final ContentGateway contentGateway;


    /** 获取全部标签列表（Write 页面标签选择器用） */
    @GetMapping("/all")
    public Result<List<TagVO>> allTags() {
        return Result.success(contentGateway.getAllTags());
    }

    /** 热门标签 Top N（可选 categoryId 按分类筛选） */
    @GetMapping("/hot")
    public Result<List<TagVO>> hotTags(
            @RequestParam(defaultValue = "20") int limit,
            @RequestParam(required = false) Long categoryId) {
        return Result.success(contentGateway.getHotTags(limit, categoryId));
    }

    /** 按标签筛选文章 */
    @GetMapping("/{tagId}/articles")
    public Result<PageResult<PublicArticleVO>> articles(
            @PathVariable Long tagId,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        // 阶段 1.10：分页查询收口到 ArticleService（原来直接调 ArticleMapper.selectByTag）
        PageResult<PublicArticleVO> result = contentGateway.pageByTag(pageNum, pageSize, tagId);
        if (result.getRecords() != null) result.setRecords(contentGateway.enrichTags(result.getRecords()));
        return Result.success(result);
    }
}
