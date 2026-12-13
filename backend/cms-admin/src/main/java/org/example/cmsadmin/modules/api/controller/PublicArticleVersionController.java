package org.example.cmsadmin.modules.api.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.modules.article.dto.ArticleBriefDTO;
import org.example.cmsadmin.modules.article.vo.ArticleVersionVO;
import org.example.cmsadmin.integration.content.ContentGateway;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 文章版本历史 API
 * <p>
 * 提供版本列表、详情查看和一键回滚，仅文章作者可操作。
 * </p>
 */
@RestController
@RequestMapping("/public/user/articles")
@RequiredArgsConstructor
public class PublicArticleVersionController {

    /** 3F-3：内容域调用适配层 */
    private final ContentGateway contentGateway;

    /**
     * 获取文章版本列表（仅返回摘要信息，不含正文）
     *
     * @param articleId 文章ID
     * @return 版本列表（按版本号降序）
     */
    @GetMapping("/{articleId}/versions")
    public Result<List<ArticleVersionVO>> listVersions(@PathVariable Long articleId) {
        checkAuthor(articleId);
        List<ArticleVersionVO> versions = contentGateway.listArticleVersions(articleId);
        return Result.success(versions);
    }

    /**
     * 获取版本详情（含正文，用于预览）
     *
     * @param versionId 版本ID
     * @return 版本完整信息
     */
    @GetMapping("/versions/{versionId}")
    public Result<ArticleVersionVO> versionDetail(@PathVariable Long versionId) {
        ArticleVersionVO version = contentGateway.getArticleVersion(versionId);
        checkAuthor(version.getArticleId());
        return Result.success(version);
    }

    /**
     * 回滚到指定版本
     * <p>
     * 将文章的 title / content / contentMarkdown 恢复为选中版本的内容，
     * 并在回滚前先保存当前版本快照（标注"回滚前快照"），确保可撤销回滚。
     * </p>
     *
     * @param articleId 文章ID
     * @param versionId 要回滚到的版本ID
     * @return 回滚后的文章信息
     */
    @PostMapping("/{articleId}/versions/{versionId}/rollback")
    public Result<Void> rollback(@PathVariable Long articleId, @PathVariable Long versionId) {
        checkAuthor(articleId);
        // 3F-5：回滚的"回滚前快照 + 写回目标版本 + 记录"整体在内容域内完成（同库同服务，边界更清晰）
        contentGateway.rollbackVersion(articleId, versionId);
        return Result.success(null);
    }

    /** 验证当前用户是文章作者 */
    private void checkAuthor(Long articleId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            throw new BusinessException(401, "请先登录");
        }
        Long userId = ((UserPrincipal) authentication.getPrincipal()).getId();
        // 阶段 1.10：只需要作者ID，用精简信息接口即可（不用拿整个实体）
        ArticleBriefDTO brief = contentGateway.getArticleBrief(articleId);
        if (brief == null) {
            throw new BusinessException("文章不存在");
        }
        if (!brief.getAuthorId().equals(userId)) {
            throw new BusinessException("无权操作此文章");
        }
    }
}
