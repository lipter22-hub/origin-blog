package org.example.cmscontent.modules.article.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmscontent.config.ContentMqConstants;
import org.example.cmscontent.utils.ContentOssUploadUtil;
import org.example.cmscontent.modules.article.dto.My_ArticleQueryParam;
import org.example.cmscontent.modules.article.entity.Article;
import org.example.cmscontracts.event.AuditMessage;
import org.example.cmscontent.event.ContentAuditEventPublisher;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmscontent.modules.article.service.ArticleService;
import org.example.cmscontent.modules.article.vo.ArticleVO;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/my_article")
@RequiredArgsConstructor
public class My_ArticleController {

    private final ArticleService articleService;
    private final ContentOssUploadUtil ossUploadUtil;
    private final ContentAuditEventPublisher auditEventPublisher;
    private final RabbitTemplate rabbitTemplate;


    /**
     * 获取当前用户发布的文章列表
     *
     * @param param 查询参数
     * @return 文章列表
     */
    @GetMapping("/my")
    public Result<PageResult<ArticleVO>> myArticles(My_ArticleQueryParam param) {
        // 获取当前登录用户角色
        Authentication authentication = getAuthentication();
        //如果未登录 返回错误信息
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            return Result.error("用户未登录");
        }
        PageResult<ArticleVO> page = articleService.pageMy_Articles(param);
        return Result.success(page);
    }

    /**
     * 发表文章
     *
     * @param article 文章
     * @return 是否成功
     */
    @PostMapping("/write")
    public Result writeArticle(Article article) {
        Authentication authentication = getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            return Result.error(401, "用户未登录");
        }
        UserPrincipal currentUser = (UserPrincipal) authentication.getPrincipal();
        article.setAuthorId(currentUser.getId());
        article.setAuthorName(currentUser.getNickname() != null ? currentUser.getNickname() : currentUser.getUsername());
        article.setAuthorAvatar(currentUser.getAvatar());
        articleService.createArticle(article);
        return Result.success();
    }

    /**
     * 删除文章（逻辑删除，同时清理标签关联）
     *
     * @param id 文章ID
     * @return 是否成功
     */
    @DeleteMapping("/{id}")
    @Transactional
    public Result deleteArticle(@PathVariable Long id) {
        Authentication authentication = getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            return Result.error("用户未登录");
        }
        UserPrincipal currentUser = (UserPrincipal) authentication.getPrincipal();

        // 验证文章存在且属于当前用户
        Article article = articleService.getArticleForUpdate(id);
        if (article == null) return Result.error("文章不存在");
        if (!article.getAuthorId().equals(currentUser.getId())) return Result.error("无权操作此文章");

        articleService.removeArticleWithTags(id);
        return Result.success();
    }

    /**
     * 修改文章
     * <p>
     * 当状态变更为 2（下架）时，自动从 SecurityContext 获取当前操作人，
     * 写入审核记录到 cms_audit_log 并更新文章的 auditor_id 字段
     * </p>
     *
     * @param article 文章（请求体）
     * @param reason  审核原因（请求参数，仅下架时需要，审核员填写）
     * @return 是否成功
     */
    @PutMapping
    @CacheEvict(value = "articleDetail", key = "#article.id")
    @Transactional
    public Result updateArticle(@RequestBody Article article, @RequestParam(required = false) String reason) {
        // 获取当前登录用户
        Authentication authentication = getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            return Result.error("用户未登录");
        }
        UserPrincipal currentUser = (UserPrincipal) authentication.getPrincipal();

        // 2. 查询旧文章
        Article oldArticle = articleService.getArticleForUpdate(article.getId());
        if (oldArticle == null) return Result.error("文章不存在");
        String oldCover = oldArticle.getCover();
        String newCover = article.getCover();
        Integer oldStatus = oldArticle.getStatus();

        // 3. 更新文章（先更新数据库）
        oldArticle.setTitle(article.getTitle());
        oldArticle.setCategoryId(article.getCategoryId());
        oldArticle.setSummary(article.getSummary());
        oldArticle.setContent(article.getContent());
        oldArticle.setStatus(article.getStatus());
        oldArticle.setCover(newCover);

        // 4. 如果状态变为下架（status=2），记录审核信息并发送 RabbitMQ 通知给作者
        if (article.getStatus() != null && article.getStatus() == 2 && (oldStatus == null || oldStatus != 2)) {
            oldArticle.setAuditorId(currentUser.getId());
            auditEventPublisher.record("ARTICLE", article.getId(), "OFFLINE", reason);

            // 发送审计通知到 RabbitMQ → AuditConsumer → cms_notification(type=4)
            AuditMessage auditMessage = new AuditMessage();
            auditMessage.setType(4);  // 4=文章下架
            auditMessage.setTargetUserId(oldArticle.getAuthorId());  // 通知文章作者
            auditMessage.setArticleId(oldArticle.getId());
            auditMessage.setArticleTitle(oldArticle.getTitle());
            auditMessage.setReason(reason);
            auditMessage.setAuditorNickname(currentUser.getNickname());
            rabbitTemplate.convertAndSend(ContentMqConstants.AUDIT_EXCHANGE,
                    ContentMqConstants.AUDIT_ROUTING_KEY, auditMessage);
        }

        articleService.saveArticle(oldArticle);

        // 如果前端传了标签，同步到 cms_article_tag（null 表示不修改）
        if (article.getTagIds() != null) {
            articleService.syncArticleTags(article.getId(), article.getTagIds());
        }

// 5. 删除旧封面（后删除 OSS 文件，失败不影响主流程）
        if (oldCover != null && !oldCover.equals(newCover)) {
            try {
                ossUploadUtil.deleteFile(oldCover);
            } catch (Exception e) {
                log.warn("删除旧封面文件失败: {}", oldCover, e);
            }
        }
        return Result.success();
    }

    @PutMapping("/user-top/{id}")
    public Result toggleUserTop(@PathVariable Long id) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            return Result.error("用户未登录");
        }
        UserPrincipal user = (UserPrincipal) authentication.getPrincipal();
        // 作者校验 + 只更新 user_top 一列，都在 Service 内
        return Result.success(articleService.toggleUserTop(id, user.getId()));
    }

    /**
     * 获取当前登录用户
     *
     * @return 当前登录用户
     */
    private Authentication getAuthentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }
}
