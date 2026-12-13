package org.example.cmscontent.internal.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.Result;
import org.example.cmscontent.modules.article.dto.ArticleContentDTO;
import org.example.cmscontent.modules.article.service.ArticleService;
import org.example.cmscontent.modules.article.service.ArticleVersionService;
import org.example.cmscontent.modules.article.vo.ArticleVersionVO;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 内容域版本内部 API（3F-5）
 *
 * <h3>为什么回滚实现在内容域</h3>
 * <p>
 * 版本表 {@code cms_article_version} 与文章同库同服务。回滚 = 读当前正文 + 存回滚前快照 +
 * 写回目标版本 + 存回滚记录，四步都依赖内容域数据；放在内容域内实现可以保持原子性边界，
 * BFF 只做"作者校验 + 转发"。
 * </p>
 */
@RestController
@RequestMapping("/internal/content")
@RequiredArgsConstructor
public class InternalArticleVersionController {

    private final ArticleVersionService articleVersionService;
    private final ArticleService articleService;

    /**
     * 文章版本列表（不含正文）
     *
     * @param articleId 文章ID
     * @return 版本列表（按版本号降序）
     */
    @GetMapping("/articles/{articleId}/versions")
    public Result<List<ArticleVersionVO>> getVersions(@PathVariable Long articleId) {
        return Result.success(articleVersionService.getVersions(articleId));
    }

    /**
     * 版本详情（含正文）
     *
     * @param versionId 版本ID
     * @return 版本详情
     */
    @GetMapping("/versions/{versionId}")
    public Result<ArticleVersionVO> getVersionDetail(@PathVariable Long versionId) {
        return Result.success(articleVersionService.getVersionDetail(versionId));
    }

    /**
     * 回滚到指定版本
     *
     * <p>步骤：校验版本归属 → 保存当前正文为"回滚前快照" → 写回目标版本内容 → 记录回滚操作。
     * 无论成功失败都不会丢当前正文（先快照后写回）。</p>
     *
     * @param articleId 文章ID
     * @param versionId 目标版本ID
     * @return 成功
     */
    @PostMapping("/articles/{articleId}/versions/{versionId}/rollback")
    @CacheEvict(value = "articleDetail", key = "#articleId")
    public Result<Void> rollback(@PathVariable Long articleId, @PathVariable Long versionId) {
        ArticleVersionVO target = articleVersionService.getVersionDetail(versionId);
        if (target == null || !articleId.equals(target.getArticleId())) {
            throw new org.example.cmsadmin.common.exception.BusinessException("版本不属于该文章");
        }
        ArticleContentDTO current = articleService.getArticleContent(articleId);
        if (current == null) {
            throw new org.example.cmsadmin.common.exception.BusinessException("文章不存在");
        }
        // 回滚前快照
        articleVersionService.saveVersion(articleId, current.getTitle(),
                current.getContent(), current.getContentMarkdown(), "回滚前快照");
        // 写回目标版本
        String newContent = target.getContent() != null ? target.getContent() : "";
        String newMarkdown = target.getContentMarkdown() != null ? target.getContentMarkdown() : "";
        articleService.restoreVersionContent(articleId, target.getTitle(), newContent, newMarkdown);
        // 记录回滚操作
        articleVersionService.saveVersion(articleId, target.getTitle(), newContent, newMarkdown,
                "回滚至 v" + target.getVersion());
        return Result.success(null);
    }
}
