package org.example.cmscontent.internal.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmscontent.modules.article.dto.ArticleBriefDTO;
import org.example.cmscontent.modules.article.dto.ArticleCardDTO;
import org.example.cmscontent.modules.article.dto.ArticleContentDTO;
import org.example.cmscontent.modules.article.dto.ArticleSitemapDTO;
import org.example.cmscontent.modules.article.dto.ArticleStatRowDTO;
import org.example.cmscontent.modules.article.dto.ArticleStatsDTO;
import org.example.cmscontent.modules.article.dto.ArticleStatsQuery;
import org.example.cmscontent.modules.article.dto.ArticleSummaryContextDTO;
import org.example.cmscontent.modules.article.dto.DashboardContentStatsDTO;
import org.example.cmscontent.modules.article.dto.EditorArticleStatsDTO;
import org.example.cmscontent.modules.article.dto.PublicArticleQueryParam;
import org.example.cmscontent.modules.article.service.ArticleService;
import org.example.cmscontent.modules.article.vo.ArticlefavoritesAndlikeStatusVO;
import org.example.cmscontent.modules.article.vo.PublicArticleVO;
import org.example.cmscontent.modules.article.vo.TopAuthorVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 内容域内部读接口（3F-1）：供 admin BFF / 报表 / AI 通过 Feign 调用
 *
 * <h3>安全约定</h3>
 * <p>
 * 路径统一 {@code /internal/content/**}：网关永远不暴露；内容域安全链对该前缀 permitAll，
 * 但**所有请求必须带 HMAC 内部签名**（由 cms-common-web 的 Feign 拦截器自动加）。
 * 需要"当前用户"的接口（如公开详情里的点赞/收藏标记）由 admin 侧身份拦截器透传
 * {@code X-User-*}，这里通过 SecurityContext 读取，行为与主站本地调用一致。
 * </p>
 */
@RestController
@RequestMapping("/internal/content/articles")
@RequiredArgsConstructor
public class InternalArticleReadController {

    private final ArticleService articleService;

    /**
     * 公开文章分页（支持"关注 Tab"的作者集合过滤）
     *
     * @param authorIds 作者ID集合；为空时走普通公开分页
     * @param param     查询参数
     * @return 公开文章分页
     */
    @PostMapping("/public-page")
    public Result<PageResult<PublicArticleVO>> pagePublicArticles(
            @RequestParam(required = false) List<Long> authorIds,
            @Valid @RequestBody PublicArticleQueryParam param) {
        if (authorIds == null || authorIds.isEmpty()) {
            return Result.success(articleService.pagePublicArticles(param));
        }
        return Result.success(articleService.pagePublicArticles(param, authorIds));
    }

    /**
     * 公开文章详情（含作者头像、点赞/收藏标记；匿名访问时标记为 false）
     *
     * @param id 文章ID
     * @return 公开文章详情
     */
    @GetMapping("/{id}")
    public Result<PublicArticleVO> getPublicArticle(@PathVariable Long id) {
        return Result.success(articleService.getPublicArticle(id));
    }

    /**
     * 记录一次公开文章阅读（自增阅读量 + 写阅读历史事件）
     * <p>
     * 由 admin BFF 在读取详情缓存后通过 Feign 调用；标题/封面作为阅读历史快照传入。
     * 文章不存在/已下架时返回 data=null，不抛业务异常。
     * </p>
     *
     * @param id    文章ID
     * @param title 文章标题快照
     * @param cover 文章封面快照
     * @return 自增后的阅读量；文章不存在/未发布时为 null
     */
    @PostMapping("/{id}/view")
    public Result<Integer> recordPublicView(@PathVariable Long id,
                                            @RequestParam(required = false) String title,
                                            @RequestParam(required = false) String cover) {
        return Result.success(articleService.recordPublicView(id, title, cover));
    }

    /**
     * 热门文章 Top10
     *
     * @return 热门文章列表
     */
    @GetMapping("/hot")
    public Result<List<PublicArticleVO>> getHotArticles() {
        return Result.success(articleService.getHotArticles());
    }

    /**
     * Top 作者
     *
     * @return Top 作者列表
     */
    @GetMapping("/top-authors")
    public Result<List<TopAuthorVO>> getTopAuthors() {
        return Result.success(articleService.getTopAuthors());
    }

    /**
     * 单篇文章精简信息
     *
     * @param id 文章ID
     * @return 精简信息（不存在时 data=null）
     */
    @GetMapping("/{id}/brief")
    public Result<ArticleBriefDTO> getArticleBrief(@PathVariable Long id) {
        return Result.success(articleService.getArticleBrief(id));
    }

    /**
     * 批量文章精简信息
     *
     * @param articleIds 文章ID集合
     * @return id → 精简信息（缺失的 ID 不出现在 Map 里）
     */
    @PostMapping("/briefs")
    public Result<Map<Long, ArticleBriefDTO>> getArticleBriefs(@RequestBody Collection<Long> articleIds) {
        return Result.success(articleService.getArticleBriefs(articleIds));
    }

    /**
     * 批量文章标题
     *
     * @param articleIds 文章ID集合
     * @return id → 标题（缺失的 ID 不出现）
     */
    @PostMapping("/titles")
    public Result<Map<Long, String>> getArticleTitles(@RequestBody Collection<Long> articleIds) {
        return Result.success(articleService.getArticleTitles(articleIds));
    }

    /**
     * 文章正文（版本回滚页 / AI 审核用）
     *
     * @param id 文章ID
     * @return 正文
     */
    @GetMapping("/{id}/content")
    public Result<ArticleContentDTO> getArticleContent(@PathVariable Long id) {
        return Result.success(articleService.getArticleContent(id));
    }

    /**
     * 可索引文章列表（AI 向量索引用）
     *
     * @return 可索引文章
     */
    @PostMapping("/indexable")
    public Result<List<ArticleContentDTO>> listIndexableArticles() {
        return Result.success(articleService.listIndexableArticles());
    }

    /**
     * 站点地图条目
     *
     * @return sitemap 条目
     */
    @PostMapping("/sitemap")
    public Result<List<ArticleSitemapDTO>> listSitemapEntries() {
        return Result.success(articleService.listSitemapEntries());
    }

    /**
     * 推荐卡片
     *
     * @param articleIds 候选文章ID集合
     * @return 推荐卡片
     */
    @PostMapping("/recommend-cards")
    public Result<List<ArticleCardDTO>> getRecommendCards(@RequestBody Collection<Long> articleIds) {
        return Result.success(articleService.getRecommendCards(articleIds));
    }

    /**
     * 按标签分页
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param tagId    标签ID
     * @return 公开文章分页
     */
    @GetMapping("/by-tag")
    public Result<PageResult<PublicArticleVO>> pageByTag(
            @RequestParam int pageNum,
            @RequestParam int pageSize,
            @RequestParam Long tagId) {
        return Result.success(articleService.pageByTag(pageNum, pageSize, tagId));
    }

    /**
     * 按作者分页（作者主页用）
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param authorId 作者ID
     * @return 公开文章分页
     */
    @GetMapping("/by-author")
    public Result<PageResult<PublicArticleVO>> pagePublicByAuthor(
            @RequestParam int pageNum,
            @RequestParam int pageSize,
            @RequestParam Long authorId) {
        return Result.success(articleService.pagePublicByAuthor(pageNum, pageSize, authorId));
    }

    /**
     * 我的草稿分页
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param authorId 作者ID
     * @return 草稿分页
     */
    @GetMapping("/drafts")
    public Result<PageResult<PublicArticleVO>> pageDraftsByAuthor(
            @RequestParam int pageNum,
            @RequestParam int pageSize,
            @RequestParam Long authorId) {
        return Result.success(articleService.pageDraftsByAuthor(pageNum, pageSize, authorId));
    }

    /**
     * 我的收藏分页
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param userId   用户ID
     * @return 收藏文章分页
     */
    @GetMapping("/favorites")
    public Result<PageResult<PublicArticleVO>> pageFavorites(
            @RequestParam int pageNum,
            @RequestParam int pageSize,
            @RequestParam Long userId) {
        return Result.success(articleService.pageFavorites(pageNum, pageSize, userId));
    }

    /**
     * 编辑页回显（含正文，作者/管理员可见）
     *
     * @param id     文章ID
     * @param userId 当前用户ID
     * @return 编辑回显数据
     */
    @GetMapping("/{id}/edit")
    public Result<PublicArticleVO> getForEdit(@PathVariable Long id, @RequestParam Long userId) {
        return Result.success(articleService.getForEdit(id, userId));
    }

    /**
     * AI 摘要上下文（正文 + 已有摘要等）
     *
     * @param id 文章ID
     * @return 摘要上下文
     */
    @GetMapping("/{id}/summary-context")
    public Result<ArticleSummaryContextDTO> getSummaryContext(@PathVariable Long id) {
        return Result.success(articleService.getSummaryContext(id));
    }

    /**
     * 批量补标签（注意：服务原有实现是"就地修改入参列表"，
     * 跨服务后必须把修改后的列表返回给调用方，不能像本地调用那样忽略返回值）
     *
     * @param vos 文章公开 VO 列表
     * @return 已补标签的列表
     */
    @PostMapping("/enrich-tags")
    public Result<List<PublicArticleVO>> enrichTags(@RequestBody List<PublicArticleVO> vos) {
        articleService.enrichTags(vos);
        return Result.success(vos);
    }

    /**
     * 作者文章统计
     *
     * @param authorId 作者ID
     * @return 文章统计
     */
    @GetMapping("/stats")
    public Result<ArticleStatsDTO> getArticleStats(@RequestParam Long authorId) {
        return Result.success(articleService.getArticleStats(authorId));
    }

    /**
     * 多条件统计查询（报表 / AI Function Calling 用）
     *
     * @param query 统计查询条件
     * @return 统计行
     */
    @PostMapping("/stats/query")
    public Result<List<ArticleStatRowDTO>> queryArticleStats(@RequestBody ArticleStatsQuery query) {
        return Result.success(articleService.queryArticleStats(query));
    }

    /**
     * 作者的文章ID列表
     *
     * @param authorId 作者ID
     * @return 文章ID列表
     */
    @GetMapping("/ids-by-author")
    public Result<List<Long>> getArticleIdsByAuthor(@RequestParam Long authorId) {
        return Result.success(articleService.getArticleIdsByAuthor(authorId));
    }

    /**
     * 仪表盘内容统计（admin 角色传 authorId=null 表示全站）
     *
     * @param authorId 作者ID；null 表示全站
     * @return 仪表盘内容统计
     */
    @GetMapping("/dashboard-content-stats")
    public Result<DashboardContentStatsDTO> getDashboardContentStats(@RequestParam(required = false) Long authorId) {
        return Result.success(articleService.getDashboardContentStats(authorId));
    }

    /**
     * 编辑者文章统计（dashboard/statistics 用）
     *
     * @param authorId 作者ID；null 表示全站
     * @return 编辑者文章统计
     */
    @GetMapping("/editor-stats")
    public Result<EditorArticleStatsDTO> getEditorArticleStats(@RequestParam(required = false) Long authorId) {
        return Result.success(articleService.getEditorArticleStats(authorId));
    }

    /**
     * 获取文章收藏和点赞状态
     *
     * @param userId
     * @param articleId
     * @return
     */
    @GetMapping("/favoritesAndlikeStatus")
    public Result<ArticlefavoritesAndlikeStatusVO> getFavoritesAndLikeStatus(@RequestParam("userId") Long userId, @RequestParam("articleId") Long articleId) {
        ArticlefavoritesAndlikeStatusVO status = articleService.getFavoritesAndLikeStatus(userId, articleId);
        return Result.success(status);
    }
}
