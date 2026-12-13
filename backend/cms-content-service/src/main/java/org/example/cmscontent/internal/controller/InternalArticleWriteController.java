package org.example.cmscontent.internal.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.result.Result;
import org.example.cmscontent.internal.InternalUserSupport;
import org.example.cmscontent.internal.dto.InternalRequests;
import org.example.cmscontent.modules.article.dto.ArticleDraftParam;
import org.example.cmscontent.modules.article.dto.ArticlePublishResultDTO;
import org.example.cmscontent.modules.article.service.ArticleService;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

/**
 * 内容域内部写接口（3F-1）：供 admin BFF 的用户端接口通过 Feign 调用
 *
 * <h3>身份来源</h3>
 * <p>
 * 这些方法原来在主站里直接读 SecurityContext 取作者/操作人。跨服务后由 admin 侧
 * Feign 身份拦截器透传 {@code X-User-*}，内容域这里用 {@link InternalUserSupport} 还原，
 * **业务实现本身零改动**。
 * </p>
 *
 * <h3>错误语义</h3>
 * <p>
 * 业务异常仍由内容域全局异常处理器转成 HTTP 200 + code≠200；
 * admin 侧适配层负责检查 code 并重抛 BusinessException（前端体验不变）。
 * </p>
 */
@Slf4j
@RestController
@RequestMapping("/internal/content/articles")
@RequiredArgsConstructor
public class InternalArticleWriteController {

    private final ArticleService articleService;

    /**
     * 新建草稿
     *
     * @param param 草稿参数
     * @return 新文章ID
     */
    @PostMapping("/drafts")
    public Result<Long> createDraft(
            @RequestBody ArticleDraftParam param,
            @RequestParam(required = false) String authorName,
            @RequestParam(required = false) String authorAvatar) {
        UserPrincipal user = InternalUserSupport.requireUser();
        // 作者名/头像以 BFF 传入值为准（网关身份头里可能没有 nickname），缺省回落到身份信息
        String name = (authorName != null && !authorName.isBlank())
                ? authorName : (user.getNickname() != null ? user.getNickname() : user.getUsername());
        String avatar = (authorAvatar != null && !authorAvatar.isBlank()) ? authorAvatar : user.getAvatar();
        Long id = articleService.createDraft(user.getId(), name, avatar, param);
        return Result.success(id);
    }

    /**
     * 更新草稿
     *
     * @param id    草稿ID
     * @param param 草稿参数
     * @return 成功
     */
    @PutMapping("/drafts/{id}")
    @CacheEvict(value = {"articleDetail", "hotArticles"}, allEntries = true)
    public Result<Void> updateDraft(@PathVariable Long id, @RequestBody ArticleDraftParam param) {
        articleService.updateDraft(id, InternalUserSupport.requireUserId(), param);
        return Result.success(null);
    }

    /**
     * 发布草稿（可带定时发布时间）
     *
     * @param id                   草稿ID
     * @param scheduledPublishTime 定时发布时间 ISO 字符串；为空表示立即发布
     * @return 发布结果（scheduled / summaryMissing / plainText）
     */
    @PutMapping("/drafts/{id}/publish")
    @CacheEvict(value = {"articleDetail", "hotArticles"}, allEntries = true)
    public Result<ArticlePublishResultDTO> publishDraft(
            @PathVariable Long id,
            @RequestParam(required = false) String scheduledPublishTime) {
        LocalDateTime scheduled = null;
        if (scheduledPublishTime != null && !scheduledPublishTime.isBlank()) {
            scheduled = LocalDateTime.parse(scheduledPublishTime);
        }
        ArticlePublishResultDTO result =
                articleService.publishDraft(id, InternalUserSupport.requireUserId(), scheduled);
        return Result.success(result);
    }

    /**
     * 用户自行下架自己的文章
     *
     * @param id 文章ID
     * @return 成功
     */
    @PutMapping("/{id}/offline")
    @CacheEvict(value = {"articleDetail", "hotArticles"}, allEntries = true)
    public Result<Void> offlineArticle(@PathVariable Long id) {
        articleService.offlineArticle(id, InternalUserSupport.requireUserId());
        return Result.success(null);
    }

    /**
     * 删除自己的文章
     *
     * @param id 文章ID
     * @return 成功
     */
    @DeleteMapping("/{id}")
    @CacheEvict(value = {"articleDetail", "hotArticles"}, allEntries = true)
    public Result<Void> deleteOwnArticle(@PathVariable Long id) {
        articleService.deleteOwnArticle(id, InternalUserSupport.requireUserId());
        return Result.success(null);
    }

    /**
     * 点赞 / 取消点赞（切换）
     *
     * @param id 文章ID
     * @return 成功
     */
    @PostMapping("/{id}/like")
    public Result<Void> likeArticle(@PathVariable Long id) {
        // 方法内部自己读 SecurityContext（透传的身份），这里不传 userId，保持原实现
        articleService.likeArticle(id);
        return Result.success(null);
    }

    /**
     * 收藏 / 取消收藏（切换）
     *
     * @param id 文章ID
     * @return 收藏后的状态
     */
    @PostMapping("/{id}/favorite")
    public Result<Boolean> favoriteArticle(@PathVariable Long id) {
        return Result.success(articleService.favoriteArticle(id));
    }

    /**
     * 版本回滚：把历史版本内容写回文章
     *
     * @param id      文章ID
     * @param request 标题/正文/Markdown
     * @return 成功
     */
    @PutMapping("/{id}/version-content")
    @CacheEvict(value = "articleDetail", key = "#id")
    public Result<Void> restoreVersionContent(@PathVariable Long id,
                                              @RequestBody InternalRequests.RestoreVersionRequest request) {
        articleService.restoreVersionContent(id, request.getTitle(), request.getContent(),
                request.getContentMarkdown());
        return Result.success(null);
    }

    /**
     * AI 摘要写回（系统调用，无需登录态）
     *
     * @param id      文章ID
     * @param request 摘要
     * @return 成功
     */
    @PostMapping("/{id}/ai-summary")
    @CacheEvict(value = "articleDetail", key = "#id")
    public Result<Void> updateAiSummary(@PathVariable Long id,
                                        @RequestBody InternalRequests.UpdateAiSummaryRequest request) {
        articleService.updateAiSummary(id, request.getSummary());
        return Result.success(null);
    }

    /**
     * AI 风险等级写回（系统调用，无需登录态）
     *
     * @param id      文章ID
     * @param request 风险等级
     * @return 成功
     */
    @PostMapping("/{id}/ai-risk")
    @CacheEvict(value = "articleDetail", key = "#id")
    public Result<Void> updateAiRisk(@PathVariable Long id,
                                     @RequestBody InternalRequests.UpdateAiRiskRequest request) {
        articleService.updateAiRisk(id, request.getAiRisk());
        return Result.success(null);
    }
}
