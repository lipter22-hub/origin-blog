package org.example.cmsadmin.modules.api.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.annotation.RateLimit;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.integration.interaction.InteractionGateway;
import org.example.cmsadmin.modules.user.dto.UserBriefDTO;
import org.example.cmsadmin.modules.user.dto.UserProfileDTO;
import org.example.cmsadmin.modules.article.dto.ArticleDraftParam;
import org.example.cmsadmin.modules.article.dto.ArticlePublishResultDTO;
import org.example.cmsadmin.modules.article.dto.PublicArticleQueryParam;
import org.example.cmsadmin.modules.article.vo.PublicArticleVO;
import org.example.cmsadmin.modules.user.dto.UserProfileUpdateDto;
import org.example.cmsadmin.common.config.RabbitMQConfig;
import org.example.cmsadmin.common.mq.AiAuditMessage;
import org.example.cmsadmin.modules.ai.service.AiSummaryService;
import org.example.cmsadmin.modules.api.client.AiGateway;
import org.example.cmsadmin.integration.content.ContentGateway;
import org.example.cmscontracts.ai.IndexArticleCommand;

import org.example.cmsadmin.integration.user.UserDomainGateway;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * 用户端个人中心公开 API
 * <p>
 * 提供个人信息查询/修改、文章/收藏/关注/粉丝列表等接口
 * </p>
 */
@RestController
@RequestMapping("/public/user")
@RequiredArgsConstructor
@Slf4j
public class PublicUserController {

    /** 3F-4：内容域调用适配层（写路径已切） */
    private final ContentGateway contentGateway;
    private final UserDomainGateway userDomainGateway;
    private final InteractionGateway interactionGateway;

    private final AiSummaryService aiSummaryService;
    private final RabbitTemplate rabbitTemplate;
    /** 阶段 3.6：带熔断；跳闸时返回 false，只记日志、不阻断发文 */
    private final AiGateway aiGateway;


    /**
     * 当前用户个人中心数据
     * <p>
     * 返回用户信息 + 文章数/关注数/粉丝数统计
     * </p>
     */
    @GetMapping("/profile")
    public Result<Map<String, Object>> myProfile() {
        Long userId = getCurrentUserId();
        if (userId == null) throw new BusinessException(401, "请先登录");
        return Result.success(buildProfile(userId));
    }

    /**
     * 指定用户的公开主页
     */
    @GetMapping("/profile/{id}")
    public Result<Map<String, Object>> userProfile(@PathVariable Long id) {
        return Result.success(buildProfile(id));
    }

    /** 构建用户主页数据 */
    private Map<String, Object> buildProfile(Long userId) {
        // 阶段 1.10：改为走用户域的 Service，不再直接查 cms_user
        UserProfileDTO user = userDomainGateway.getPublicProfile(userId);
        if (user == null) throw new BusinessException("用户不存在");

        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("id", user.getId());
        profile.put("username", user.getUsername());
        profile.put("nickname", user.getNickname() != null ? user.getNickname() : user.getUsername());
        profile.put("avatar", user.getAvatar());
        profile.put("remark", user.getRemark());
        profile.put("email", user.getEmail());
        profile.put("emailNotify", user.getEmailNotify() != null ? user.getEmailNotify() : 1);
        profile.put("phone", user.getPhone());
        profile.put("gender", user.getGender());
        profile.put("birthday", user.getBirthday());
        profile.put("createTime", user.getCreateTime());

        // 统计：文章数问文章域，关注/粉丝数问关注域
        profile.put("articleCount", contentGateway.getArticleStats(userId).getPublished());
        profile.put("followingCount", interactionGateway.countFollowing(userId));
        profile.put("followerCount", interactionGateway.countFollowers(userId));

        return profile;
    }

    /**
     * 当前用户的草稿列表（分页）
     */
    @GetMapping("/drafts")
    public Result<PageResult<PublicArticleVO>> myDrafts(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        Long userId = getCurrentUserId();
        if (userId == null) throw new BusinessException(401, "请先登录");
        return Result.success(contentGateway.pageDraftsByAuthor(pageNum, pageSize, userId));
    }

    /**
     * 创建草稿
     * <p>
     * 保存文章为草稿状态（status=0），返回草稿 ID 供后续自动保存/发布使用。
     * 标签关联写入 cms_article_tag 关联表。
     * </p>
     *
     * @param param 草稿内容（title/content/contentMarkdown/cover/categoryId/summary/tagIds/scheduledPublishTime）
     * @return 包含草稿 ID 的 Map
     */
    @PostMapping("/drafts")
    @RateLimit(capacity = 20, refillRate = 20, refillPeriod = 60)
    public Result<Map<String, Object>> createDraft(@RequestBody ArticleDraftParam param) {
        Long userId = getCurrentUserId();
        if (userId == null) throw new BusinessException(401, "请先登录");

        // 作者信息由 BFF 补齐（用户域的东西 BFF 拿），其余交给文章域
        UserBriefDTO author = userDomainGateway.getUserBrief(userId);
        String authorName = author != null && author.getNickname() != null
                ? author.getNickname()
                : (author != null ? author.getUsername() : "未知用户");
        // 头像一并做快照（Step 2：文章列表不再 JOIN cms_user）
        String authorAvatar = author != null ? author.getAvatar() : null;

        // 强制草稿状态、setDeleted、同步标签都在文章域内完成
        Long newId = contentGateway.createDraft(param, authorName, authorAvatar);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", newId);
        return Result.success(result);
    }

    /**
     * 更新草稿（仅作者本人可操作）
     * <p>
     * 仅允许更新 status=0（草稿）的文章，已发布的文章不可通过此接口修改。
     * 只更新传入的非空字段，未传的字段保持原值。
     * 标签关联先删后插实现同步。
     * </p>
     *
     * @param id      草稿 ID
     * @param param 更新内容（仅更新非空字段；contentMarkdown 与 scheduledPublishTime 允许显式置空）
     */
    @PutMapping("/drafts/{id}")
    @RateLimit(capacity = 20, refillRate = 20, refillPeriod = 60)
    @CacheEvict(value = "articleDetail", key = "#id")
    public Result<Void> updateDraft(@PathVariable Long id, @RequestBody ArticleDraftParam param) {
        Long userId = getCurrentUserId();
        if (userId == null) throw new BusinessException(401, "请先登录");

        // 校验（作者/草稿状态）、字段更新、标签同步、版本快照都在文章域内
        contentGateway.updateDraft(id, param);
        return Result.success(null);
    }

    /**
     * 发布草稿
     * <p>
     * 将草稿状态从 0 改为 1（已发布），设置发布时间，并清除热门文章缓存。
     * 仅作者本人可操作，已发布的文章不可重复发布。
     * 如果文章设置了 scheduledPublishTime 且在未来，则保持草稿状态，由定时任务到时自动发布。
     * </p>
     *
     * @param id      草稿 ID
     * @param param 可带 scheduledPublishTime（定时发布时间）；即刻发布则传 null 或不传
     */
    @PutMapping("/drafts/{id}/publish")
    @CacheEvict(value = "hotArticles", allEntries = true)
    public Result<Void> publishDraft(@PathVariable Long id, @RequestBody(required = false) ArticleDraftParam param) {
        Long userId = getCurrentUserId();
        if (userId == null) throw new BusinessException(401, "请先登录");

        // 阶段 1.5：校验作者/状态、改 status、存版本快照都在文章域内；
        // BFF 只负责"发布之后要编排的事"（AI 摘要、审核消息、ES、RAG）
        ArticlePublishResultDTO published = contentGateway.publishDraft(id,
                param != null ? param.getScheduledPublishTime() : null);

        // 定时发布：只保存了定时时间，状态仍是草稿，后续动作等定时任务
        if (published.isScheduled()) {
            return Result.success(null);
        }

        // 如果没有手动填写摘要，异步调用 AI 生成
        if (published.isSummaryMissing()) {
            aiSummaryService.generateSummary(id);
        }

        // 阶段 1.11：改为投递 AI 审核消息，不再直接调用 AI 模块
        // （原来这里调 aiAuditService.auditArticle，让 api 依赖 ai；
        //   改成发消息后，审核失败/服务重启都不会影响发布流程）
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.AI_AUDIT_EXCHANGE,
                    RabbitMQConfig.AI_AUDIT_ROUTING_KEY, AiAuditMessage.articleAudit(id));
        } catch (Exception e) {
            log.warn("AI 审核消息投递失败，跳过文章审核: articleId={}", id, e);
        }
        // 异步同步到 Elasticsearch（跨服务后失败只记日志，不阻断发布 —— 保持原 @Async 静默语义）
        try {
            contentGateway.indexById(id);
        } catch (Exception e) {
            log.warn("ES 索引同步失败，稍后可通过重建索引修复: articleId={}", id, e);
        }

        // RAG 索引（提取纯文本 + 向量化 + 存入 Milvus）
        try {
            Boolean ok = aiGateway.index(new IndexArticleCommand(id, published.getPlainText()));
            if (Boolean.TRUE.equals(ok)) {
                log.info("RAG 自动索引成功: articleId={}", id);
            }
        } catch (Exception e) {
            log.warn("RAG 索引失败: articleId={}", id, e);
        }

        return Result.success(null);
    }

    /**
     * 用户自行下架自己的文章
     * <p>
     * 将已发布文章状态设为 2（下架），仅作者本人可操作。
     * 清除文章详情缓存和热门列表缓存。
     * </p>
     *
     * @param id 文章 ID
     */
    @PutMapping("/articles/{id}/offline")
    @CacheEvict(value = {"hotArticles", "articleDetail"}, allEntries = true)
    public Result<Void> offlineArticle(@PathVariable Long id) {
        Long userId = getCurrentUserId();
        if (userId == null) throw new BusinessException(401, "请先登录");

        // 校验（作者/已发布状态）+ 改 status=2 都在文章域内
        contentGateway.offlineArticle(id);

        return Result.success(null);
    }

    /**
     * 用户自行删除自己的文章（逻辑删除）
     * <p>
     * 仅作者本人可操作，草稿和已下架文章可直接删除，已发布文章建议先下架再删除。
     * 同时清理文章标签关联（cms_article_tag）并更新标签计数。
     * 清除文章详情缓存和热门列表缓存。
     * </p>
     *
     * @param id 文章 ID
     */
    @DeleteMapping("/articles/{id}")
    @CacheEvict(value = {"hotArticles", "articleDetail"}, allEntries = true)
    public Result<Void> deleteArticle(@PathVariable Long id) {
        Long userId = getCurrentUserId();
        if (userId == null) throw new BusinessException(401, "请先登录");

        // 校验作者 → 清理标签关联 → 逻辑删除，全在内容域内
        contentGateway.deleteOwnArticle(id);

        // 自审修复（3F-4）：逻辑删除后同步删 ES 索引，避免搜索/热点出现已删除文章
        try {
            contentGateway.deleteIndex(id);
        } catch (Exception e) {
            log.warn("删除文章后清理 ES 索引失败: articleId={}, err={}", id, e.getMessage());
        }

        return Result.success(null);
    }

    /**
     * 当前用户的文章列表（分页）
     */
    @GetMapping("/articles")
    public Result<PageResult<PublicArticleVO>> myArticles(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        Long userId = getCurrentUserId();
        if (userId == null) throw new BusinessException(401, "请先登录");
        PublicArticleQueryParam param = new PublicArticleQueryParam();
        param.setPageNum(pageNum);
        param.setPageSize(pageSize);
        // 使用现有公开查询，通过 authorId 过滤
        PageResult<PublicArticleVO> result = contentGateway.pagePublicByAuthor(pageNum, pageSize, userId);
        if (result.getRecords() != null) result.setRecords(contentGateway.enrichTags(result.getRecords()));
        return Result.success(result);
    }

    /**
     * 指定用户的文章列表（分页）
     */
    @GetMapping("/articles/{id}")
    public Result<PageResult<PublicArticleVO>> userArticles(
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        PageResult<PublicArticleVO> result = contentGateway.pagePublicByAuthor(pageNum, pageSize, id);
        if (result.getRecords() != null) result.setRecords(contentGateway.enrichTags(result.getRecords()));
        return Result.success(result);
    }

    /**
     * 加载文章用于编辑（仅作者本人可访问，含草稿）
     * <p>
     * 与公开文章详情接口不同，此接口：
     * 1. 仅文章作者可访问
     * 2. 返回所有状态的文章（含草稿 status=0 和已下架 status=2）
     * 3. 返回 contentMarkdown 字段供 Markdown 编辑器使用
     * 4. 返回 tagIds 和 tags 用于回显已选标签
     * </p>
     *
     * @param articleId 文章ID
     * @return 文章完整信息（含 contentMarkdown、tagIds、tags）
     */
    @GetMapping("/articles/{articleId}/edit")
    public Result<PublicArticleVO> editArticle(@PathVariable Long articleId) {
        Long userId = getCurrentUserId();
        if (userId == null) throw new BusinessException(401, "请先登录");

        // 阶段 1.5：读取实体 + 校验作者 + 查标签 + 拼 VO 全在文章域内
        return Result.success(contentGateway.getForEdit(articleId, userId));
    }

    /**
     * 收藏文章列表
     */
    @GetMapping("/favorites")
    public Result<PageResult<PublicArticleVO>> favorites(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        Long userId = getCurrentUserId();
        if (userId == null) throw new BusinessException(401, "请先登录");
        PageResult<PublicArticleVO> result = contentGateway.pageFavorites(pageNum, pageSize, userId);
        if (result.getRecords() != null) result.setRecords(contentGateway.enrichTags(result.getRecords()));
        return Result.success(result);
    }

    /**
     * 关注列表
     */
    @GetMapping("/following")
    public Result<List<Map<String, Object>>> following() {
        Long userId = getCurrentUserId();
        if (userId == null) throw new BusinessException(401, "请先登录");

        // 阶段 1.10：关注关系问关注域，"用户昵称头像"由关注域内部批量问用户域拿
        // （改造前是逐条 userMapper.selectById，N+1 查询）
        List<Map<String, Object>> result = new ArrayList<>();
        for (UserBriefDTO u : interactionGateway.listFollowing(userId)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", u.getId());
            item.put("nickname", u.getNickname() != null ? u.getNickname() : u.getUsername());
            item.put("avatar", u.getAvatar());
            result.add(item);
        }
        return Result.success(result);
    }

    /**
     * 粉丝列表
     */
    @GetMapping("/followers")
    public Result<List<Map<String, Object>>> followers() {
        Long userId = getCurrentUserId();
        if (userId == null) throw new BusinessException(401, "请先登录");

        List<Map<String, Object>> result = new ArrayList<>();
        for (UserBriefDTO u : interactionGateway.listFollowers(userId)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", u.getId());
            item.put("nickname", u.getNickname() != null ? u.getNickname() : u.getUsername());
            item.put("avatar", u.getAvatar());
            result.add(item);
        }
        return Result.success(result);
    }

    /**
     * 修改当前用户资料（昵称/简介/头像/性别/生日/手机/邮箱等用户可编辑字段）
     * <p>
     * 字段均为选填，只更新非空值对应的字段。
     * 此接口仅允许普通用户（role=user）修改自己的资料。
     * </p>
     */
    @PutMapping("/profile")
    @RateLimit(capacity = 10, refillRate = 10, refillPeriod = 60)
    public Result<Void> updateProfile(@RequestBody UserProfileUpdateDto dto) {
        Long userId = getCurrentUserId();
        if (userId == null) throw new BusinessException(401, "请先登录");
        userDomainGateway.updateCurrentProfile(dto);
        return Result.success(null);
    }

    /**
     * 获取当前用户最近阅读历史（去重，每篇文章只保留最近一次）
     *
     * @param limit 返回条数（默认10，最大50）
     */
    @GetMapping("/read-history")
    public Result<List<Map<String, Object>>> readHistory(@RequestParam(defaultValue = "10") int limit) {
        Long userId = getCurrentUserId();
        if (userId == null) throw new BusinessException(401, "请先登录");
        if (limit > 50) limit = 50;
        return Result.success(interactionGateway.recentReads(userId, limit));
    }

    /**
     * 清空当前用户全部阅读历史
     */
    @DeleteMapping("/read-history")
    public Result<Void> clearReadHistory() {
        Long userId = getCurrentUserId();
        if (userId == null) throw new BusinessException(401, "请先登录");
        interactionGateway.clearHistory(userId);
        return Result.success(null);
    }

    private Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal) {
            return ((UserPrincipal) authentication.getPrincipal()).getId();
        }
        return null;
    }
}
