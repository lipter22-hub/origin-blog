package org.example.cmscontent.modules.article.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmscontent.modules.article.dto.ArticleQueryParam;
import org.example.cmscontent.modules.article.service.ArticleService;
import org.example.cmscontent.modules.article.vo.ArticleVO;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/article")
@RequiredArgsConstructor
public class ArticleController {
    private final ArticleService articleService;


    /**
     * 分页查询文章列表
     *
     * @param param
     * @return
     */
    @RequestMapping("/page")
    public Result<PageResult<ArticleVO>> page(ArticleQueryParam param) {
        PageResult<ArticleVO> page = articleService.pageArticles(param);
        return Result.success(page);
    }

    /**
     * 根据ID查询文章
     *
     * @param id
     * @return
     */
    @GetMapping("{id}")
    public Result<ArticleVO> get(@PathVariable Long id) {
        ArticleVO article = articleService.getArticle(id);
        return Result.success(article);
    }

}
