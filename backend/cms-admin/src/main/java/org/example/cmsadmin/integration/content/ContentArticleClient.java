package org.example.cmsadmin.integration.content;

import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.modules.article.dto.ArticleBriefDTO;
import org.example.cmsadmin.modules.article.dto.ArticleCardDTO;
import org.example.cmsadmin.modules.article.dto.ArticleContentDTO;
import org.example.cmsadmin.modules.article.dto.ArticleDraftParam;
import org.example.cmsadmin.modules.article.dto.ArticlePublishResultDTO;
import org.example.cmsadmin.modules.article.dto.ArticleSitemapDTO;
import org.example.cmsadmin.modules.article.dto.ArticleStatRowDTO;
import org.example.cmsadmin.modules.article.dto.ArticleStatsDTO;
import org.example.cmsadmin.modules.article.dto.ArticleStatsQuery;
import org.example.cmsadmin.modules.article.dto.ArticleSummaryContextDTO;
import org.example.cmsadmin.modules.article.dto.DashboardContentStatsDTO;
import org.example.cmsadmin.modules.article.dto.EditorArticleStatsDTO;
import org.example.cmsadmin.modules.article.dto.PublicArticleQueryParam;
import org.example.cmsadmin.modules.article.vo.ArticleVersionVO;
import org.example.cmsadmin.modules.article.vo.ArticlefavoritesAndlikeStatusVO;
import org.example.cmsadmin.modules.article.vo.PublicArticleVO;
import org.example.cmsadmin.modules.article.vo.TopAuthorVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 内容域文章内部 API（3F-2，Feign）
 *
 * <p>对应内容域 {@code InternalArticleReadController} / {@code InternalArticleWriteController}。
 * 返回体统一 {@link Result}，业务异常也是 HTTP 200 + code≠200，必须由 {@link ContentGateway}
 * 解包后再抛 BusinessException。</p>
 */
@FeignClient(name = "cms-content-service", contextId = "contentArticleClient")
public interface ContentArticleClient {

    // ==================== 读 ====================

    /**
     * 公开文章分页（带作者集合过滤时传 authorIds）
     *
     * @param authorIds 作者ID集合（可空）
     * @param param     查询参数
     * @return 公开文章分页
     */
    @PostMapping("/internal/content/articles/public-page")
    Result<PageResult<PublicArticleVO>> pagePublicArticles(
            @RequestParam(value = "authorIds", required = false) List<Long> authorIds,
            @RequestBody PublicArticleQueryParam param);

    /**
     * 公开文章详情
     *
     * @param id 文章ID
     * @return 详情
     */
    @GetMapping("/internal/content/articles/{id}")
    Result<PublicArticleVO> getPublicArticle(@PathVariable("id") Long id);

    /**
     * 记录一次公开文章阅读（自增阅读量 + 写阅读历史事件）
     *
     * @param id    文章ID
     * @param title 文章标题快照
     * @param cover 文章封面快照
     * @return 自增后的阅读量；文章不存在/未发布时为 null
     */
    @PostMapping("/internal/content/articles/{id}/view")
    Result<Integer> recordPublicView(@PathVariable("id") Long id,
                                     @RequestParam(value = "title", required = false) String title,
                                     @RequestParam(value = "cover", required = false) String cover);

    /**
     * 热门文章
     *
     * @return 热门文章
     */
    @GetMapping("/internal/content/articles/hot")
    Result<List<PublicArticleVO>> getHotArticles();

    /**
     * Top 作者
     *
     * @return Top 作者
     */
    @GetMapping("/internal/content/articles/top-authors")
    Result<List<TopAuthorVO>> getTopAuthors();

    /**
     * 单篇精简信息
     *
     * @param id 文章ID
     * @return 精简信息
     */
    @GetMapping("/internal/content/articles/{id}/brief")
    Result<ArticleBriefDTO> getArticleBrief(@PathVariable("id") Long id);

    /**
     * 批量精简信息
     *
     * @param articleIds 文章ID集合
     * @return id → 精简信息
     */
    @PostMapping("/internal/content/articles/briefs")
    Result<Map<Long, ArticleBriefDTO>> getArticleBriefs(@RequestBody Collection<Long> articleIds);

    /**
     * 批量标题
     *
     * @param articleIds 文章ID集合
     * @return id → 标题
     */
    @PostMapping("/internal/content/articles/titles")
    Result<Map<Long, String>> getArticleTitles(@RequestBody Collection<Long> articleIds);

    /**
     * 文章正文
     *
     * @param id 文章ID
     * @return 正文
     */
    @GetMapping("/internal/content/articles/{id}/content")
    Result<ArticleContentDTO> getArticleContent(@PathVariable("id") Long id);

    /**
     * 可索引文章
     *
     * @return 可索引文章
     */
    @PostMapping("/internal/content/articles/indexable")
    Result<List<ArticleContentDTO>> listIndexableArticles();

    /**
     * 站点地图
     *
     * @return sitemap 条目
     */
    @PostMapping("/internal/content/articles/sitemap")
    Result<List<ArticleSitemapDTO>> listSitemapEntries();

    /**
     * 推荐卡片
     *
     * @param articleIds 候选文章ID
     * @return 推荐卡片
     */
    @PostMapping("/internal/content/articles/recommend-cards")
    Result<List<ArticleCardDTO>> getRecommendCards(@RequestBody Collection<Long> articleIds);

    /**
     * 按标签分页
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param tagId    标签ID
     * @return 分页
     */
    @GetMapping("/internal/content/articles/by-tag")
    Result<PageResult<PublicArticleVO>> pageByTag(@RequestParam("pageNum") int pageNum,
                                                  @RequestParam("pageSize") int pageSize,
                                                  @RequestParam("tagId") Long tagId);

    /**
     * 按作者分页
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param authorId 作者ID
     * @return 分页
     */
    @GetMapping("/internal/content/articles/by-author")
    Result<PageResult<PublicArticleVO>> pagePublicByAuthor(@RequestParam("pageNum") int pageNum,
                                                           @RequestParam("pageSize") int pageSize,
                                                           @RequestParam("authorId") Long authorId);

    /**
     * 我的草稿
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param authorId 作者ID
     * @return 草稿分页
     */
    @GetMapping("/internal/content/articles/drafts")
    Result<PageResult<PublicArticleVO>> pageDraftsByAuthor(@RequestParam("pageNum") int pageNum,
                                                           @RequestParam("pageSize") int pageSize,
                                                           @RequestParam("authorId") Long authorId);

    /**
     * 我的收藏
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param userId   用户ID
     * @return 收藏分页
     */
    @GetMapping("/internal/content/articles/favorites")
    Result<PageResult<PublicArticleVO>> pageFavorites(@RequestParam("pageNum") int pageNum,
                                                      @RequestParam("pageSize") int pageSize,
                                                      @RequestParam("userId") Long userId);

    @GetMapping("/internal/content/articles/favoritesAndlikeStatus")
    Result<ArticlefavoritesAndlikeStatusVO> getArticlefavoritesAndlikeStatus(@RequestParam("userId") Long userId, @RequestParam("articleId") Long articleId);

    /**
     * 编辑回显
     *
     * @param id     文章ID
     * @param userId 当前用户ID
     * @return 编辑回显
     */
    @GetMapping("/internal/content/articles/{id}/edit")
    Result<PublicArticleVO> getForEdit(@PathVariable("id") Long id, @RequestParam("userId") Long userId);

    /**
     * AI 摘要上下文
     *
     * @param id 文章ID
     * @return 摘要上下文
     */
    @GetMapping("/internal/content/articles/{id}/summary-context")
    Result<ArticleSummaryContextDTO> getSummaryContext(@PathVariable("id") Long id);

    /**
     * 批量补标签（返回补好的列表）
     *
     * @param vos 文章列表
     * @return 补标签后的列表
     */
    @PostMapping("/internal/content/articles/enrich-tags")
    Result<List<PublicArticleVO>> enrichTags(@RequestBody List<PublicArticleVO> vos);

    /**
     * 作者文章统计
     *
     * @param authorId 作者ID
     * @return 统计
     */
    @GetMapping("/internal/content/articles/stats")
    Result<ArticleStatsDTO> getArticleStats(@RequestParam("authorId") Long authorId);

    /**
     * 多条件统计
     *
     * @param query 查询条件
     * @return 统计行
     */
    @PostMapping("/internal/content/articles/stats/query")
    Result<List<ArticleStatRowDTO>> queryArticleStats(@RequestBody ArticleStatsQuery query);

    /**
     * 作者文章ID列表
     *
     * @param authorId 作者ID
     * @return ID 列表
     */
    @GetMapping("/internal/content/articles/ids-by-author")
    Result<List<Long>> getArticleIdsByAuthor(@RequestParam("authorId") Long authorId);

    /**
     * 仪表盘内容统计
     *
     * @param authorId 作者ID（可空）
     * @return 统计
     */
    @GetMapping("/internal/content/articles/dashboard-content-stats")
    Result<DashboardContentStatsDTO> getDashboardContentStats(
            @RequestParam(value = "authorId", required = false) Long authorId);

    /**
     * 编辑者文章统计
     *
     * @param authorId 作者ID（可空）
     * @return 统计
     */
    @GetMapping("/internal/content/articles/editor-stats")
    Result<EditorArticleStatsDTO> getEditorArticleStats(
            @RequestParam(value = "authorId", required = false) Long authorId);

    // ==================== 版本（3F-5） ====================

    /**
     * 文章版本列表
     *
     * @param articleId 文章ID
     * @return 版本列表
     */
    @GetMapping("/internal/content/articles/{articleId}/versions")
    Result<List<ArticleVersionVO>> getArticleVersions(@PathVariable("articleId") Long articleId);

    /**
     * 版本详情（含正文）
     *
     * @param versionId 版本ID
     * @return 版本详情
     */
    @GetMapping("/internal/content/versions/{versionId}")
    Result<ArticleVersionVO> getArticleVersionDetail(@PathVariable("versionId") Long versionId);

    /**
     * 回滚到指定版本（内容域内完成快照+写回+记录）
     *
     * @param articleId 文章ID
     * @param versionId 目标版本ID
     * @return 成功
     */
    @PostMapping("/internal/content/articles/{articleId}/versions/{versionId}/rollback")
    Result<Void> rollbackArticleVersion(@PathVariable("articleId") Long articleId,
                                        @PathVariable("versionId") Long versionId);
    // ==================== 写 ====================

    /**
     * 新建草稿（作者由透传身份决定）
     *
     * @param param 草稿参数
     * @return 新文章ID
     */
    @PostMapping("/internal/content/articles/drafts")
    Result<Long> createDraft(@RequestBody ArticleDraftParam param,
                           @RequestParam(value = "authorName", required = false) String authorName,
                           @RequestParam(value = "authorAvatar", required = false) String authorAvatar);

    /**
     * 更新草稿
     *
     * @param id    草稿ID
     * @param param 草稿参数
     * @return 成功
     */
    @PutMapping("/internal/content/articles/drafts/{id}")
    Result<Void> updateDraft(@PathVariable("id") Long id, @RequestBody ArticleDraftParam param);

    /**
     * 发布草稿
     *
     * @param id                   草稿ID
     * @param scheduledPublishTime 定时发布时间（ISO 字符串，可空）
     * @return 发布结果
     */
    @PutMapping("/internal/content/articles/drafts/{id}/publish")
    Result<ArticlePublishResultDTO> publishDraft(
            @PathVariable("id") Long id,
            @RequestParam(value = "scheduledPublishTime", required = false) String scheduledPublishTime);

    /**
     * 用户下架自己的文章
     *
     * @param id 文章ID
     * @return 成功
     */
    @PutMapping("/internal/content/articles/{id}/offline")
    Result<Void> offlineArticle(@PathVariable("id") Long id);

    /**
     * 删除自己的文章
     *
     * @param id 文章ID
     * @return 成功
     */
    @DeleteMapping("/internal/content/articles/{id}")
    Result<Void> deleteOwnArticle(@PathVariable("id") Long id);

    /**
     * 点赞/取消点赞
     *
     * @param id 文章ID
     * @return 成功
     */
    @PostMapping("/internal/content/articles/{id}/like")
    Result<Void> likeArticle(@PathVariable("id") Long id);

    /**
     * 收藏/取消收藏
     *
     * @param id 文章ID
     * @return 收藏状态
     */
    @PostMapping("/internal/content/articles/{id}/favorite")
    Result<Boolean> favoriteArticle(@PathVariable("id") Long id);

    /**
     * 版本内容写回
     *
     * @param id      文章ID
     * @param request 标题/正文
     * @return 成功
     */
    @PutMapping("/internal/content/articles/{id}/version-content")
    Result<Void> restoreVersionContent(@PathVariable("id") Long id,
                                       @RequestBody RestoreVersionRequest request);

    /**
     * AI 摘要写回
     *
     * @param id      文章ID
     * @param request 摘要
     * @return 成功
     */
    @PostMapping("/internal/content/articles/{id}/ai-summary")
    Result<Void> updateAiSummary(@PathVariable("id") Long id,
                                 @RequestBody UpdateAiSummaryRequest request);

    /**
     * AI 风险写回
     *
     * @param id      文章ID
     * @param request 风险等级
     * @return 成功
     */
    @PostMapping("/internal/content/articles/{id}/ai-risk")
    Result<Void> updateAiRisk(@PathVariable("id") Long id,
                              @RequestBody UpdateAiRiskRequest request);

    /**
     * 版本回滚请求体（与内容域 internal dto 字段一致）
     */
    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    class RestoreVersionRequest {
        /** 标题 */
        private String title;
        /** HTML 正文 */
        private String content;
        /** Markdown 正文 */
        private String contentMarkdown;
    }

    /**
     * AI 摘要写回请求体
     */
    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    class UpdateAiSummaryRequest {
        /** 摘要 */
        private String summary;
    }

    /**
     * AI 风险写回请求体
     */
    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    class UpdateAiRiskRequest {
        /** 风险等级 */
        private String aiRisk;
    }
}
