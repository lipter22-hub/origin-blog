package org.example.cmsadmin.modules.api.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.example.cmsadmin.common.annotation.RateLimit;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.utils.RedisLockHelper;
import org.example.cmsadmin.common.utils.RedisTaskStore;
import org.example.cmsadmin.common.utils.TaskView;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.integration.content.ContentGateway;
import org.example.cmsadmin.integration.user.AccessLogWriter;
import org.example.cmsadmin.integration.interaction.InteractionGateway;
import org.example.cmsadmin.modules.article.dto.PublicArticleQueryParam;
import org.example.cmsadmin.modules.api.dto.PublicSearchParam;
import org.example.cmsadmin.modules.article.vo.ArticlefavoritesAndlikeStatusVO;
import org.example.cmsadmin.modules.article.vo.PublicArticleVO;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;

/**
 * 用户端文章公开 API
 *
 * 提供文章列表、详情、搜索、热门、点赞、收藏等接口，部分接口需要 JWT 认证
 *
 */
@Slf4j
@RestController
@RequestMapping("/public/articles")
@RequiredArgsConstructor
public class PublicArticleController {

    /** 3F-2：内容域调用适配层（本地 Service 调用逐步切到这里） */
    private final ContentGateway contentGateway;

    /**
     * 关注服务：仅用于"关注 Tab"的读路径组合（内容域不允许访问 cms_user_follow）。
     * <p>这是 API/BFF 层职责：把"关注"翻译成 authorIds 过滤，再交给内容域。</p>
     */
    private final InteractionGateway interactionGateway;

    /**
     * 访问日志服务：文章详情 PV 统计（3G 后 /article/** 不再路由到主站，
     * 原 ArticleAccessInterceptor 已废弃，改在 BFF 详情接口直接记录）。
     */
    private final AccessLogWriter accessLogWriter;

    /**
     * ES 全量重建专用线程池。
     * <p>
     * 与 RAG 重建分开：操作的是两套独立存储，共用池会互相排队。
     * </p>
     */
    @Qualifier("esIndexExecutor")
    private final Executor esIndexExecutor;

    /** 任务快照存 Redis（阶段 2）：多实例下任何一台都能查到同一个任务的进度 */
    private static final String ES_TASK_NAMESPACE = "es:reindex:task";

    /** 任务快照存活时间：够前端轮询到最终状态，过期后查即"不存在" */
    private static final Duration ES_TASK_TTL = Duration.ofHours(1);

    private final RedisTaskStore taskStore;

    /**
     * 是否有 ES 重建在跑（全站唯一：全量重建不允许并发）
     *
     * <p>阶段 2：从 {@code AtomicBoolean}（只在单个 JVM 内有效）换成 Redis 分布式锁，
     * 多实例部署时也只有一个能跑。</p>
     */
    private static final String REINDEX_LOCK_KEY = "lock:es:reindex";

    /** 重建锁的存活时间：必须明显大于全量重建的最长耗时 */
    private static final Duration REINDEX_LOCK_TTL = Duration.ofMinutes(30);

    private final RedisLockHelper lockHelper;

    /**
     * 分页查询已发布文章列表（首页 + 分类页用）
     *
     * 支持关键词模糊搜索（标题+摘要）和分类筛选，无需登录
     *
     *
     * <p>
     * orderBy=followed 时由本层（API/BFF）组合：读当前用户关注作者 ID，
     * 再以 authorIds + latest 调用内容域；未登录/无关注直接返回空页。
     * </p>
     *
     * @param param 查询参数（keyword、categoryId、pageNum、pageSize）
     * @return 公开文章分页结果
     */
    @GetMapping
    @RateLimit(capacity = 60, refillRate = 60, refillPeriod = 60)
    public Result<PageResult<PublicArticleVO>> list(@Valid PublicArticleQueryParam param) {
        // "关注 Tab" 的组合职责在 API 层（未来是 BFF）：
        // 内容域只认识"按作者集合过滤 + 排序"，不知道"关注"是什么概念。
        if ("followed".equals(param.getOrderBy())) {
            Long userId = getCurrentUserIdOrNull();
            if (userId == null) {
                // 未登录：返回空页（与旧行为一致，避免 401 破坏首页渲染）
                return Result.success(PageResult.empty(param.getPageNum(), param.getPageSize()));
            }
            List<Long> authorIds = interactionGateway.listFollowingIds(userId);
            if (authorIds.isEmpty()) {
                // 没关注任何人：直接空页，不查文章库
                return Result.success(PageResult.empty(param.getPageNum(), param.getPageSize()));
            }
            // 翻译成内容域的语言：作者集合过滤 + 最新排序（不要传 "followed" 给内容域）
            param.setOrderBy("latest");
            return Result.success(contentGateway.pagePublicArticles(param, authorIds));
        }
        return Result.success(contentGateway.pagePublicArticles(param, null));
    }

    /**
     * 热门文章 Top10（首页右侧热门推荐用）
     *
     * 按阅读量降序排列，只返回已发布的文章
     *
     *
     * @return 热门文章列表
     */
    @GetMapping("/hot")
    public Result<List<PublicArticleVO>> hot() {
        List<PublicArticleVO> list = contentGateway.getHotArticles();
        return Result.success(list);
    }

    /**
     * 搜索文章（搜索页用）
     *
     * 按关键词模糊匹配标题和摘要，无需登录
     *
     *
     * @param param 搜索参数（keyword、pageNum、pageSize）
     * @return 搜索结果分页
     */
    @GetMapping("/search")
    @RateLimit(capacity = 30, refillRate = 30, refillPeriod = 60)
    public Result<Map<String, Object>> search(@Valid PublicSearchParam param) {
        // 优先 ES 搜索，失败回退 MySQL LIKE
        Map<String, Object> esResult = contentGateway.search(
                param.getKeyword(), param.getPageNum(), param.getPageSize());
        long esCount = contentGateway.count();
        if (esCount > 0 && !esResult.get("records").toString().equals("[]")) {
            return Result.success(esResult);
        }
        // 回退 MySQL
        PublicArticleQueryParam queryParam = new PublicArticleQueryParam();
        queryParam.setKeyword(param.getKeyword());
        queryParam.setPageNum(param.getPageNum());
        queryParam.setPageSize(param.getPageSize());
        PageResult<PublicArticleVO> page = contentGateway.pagePublicArticles(queryParam, null);
        return Result.success(Map.of("records", page.getRecords(), "total", page.getTotal(), "pages", page.getPages()));
    }

    /**
     * 批量重建 Elasticsearch 索引（异步，仅管理员）
     * <p>
     * 为什么要改（原来是 {@code @GetMapping("/reindex-es")} 无任何校验）：
     * ① 路径在 /public/** 下而 SecurityConfig 对其整体放行 → <b>任何人都能触发</b>
     * ② 是 GET → 浏览器预取、爬虫、地址栏回车都能触发
     * ③ 在请求线程里同步遍历全部文章做 bulkIndex → 文章多了会长时间占住 Tomcat 工作线程
     * ④ README 和 blog 里还写着直接 curl 这个地址，等于把"无鉴权"教给了读者
     * </p>
     * <p>
     * 与 /public/ai/reindex 保持一致的形态：POST + admin 校验 + 202 受理 + taskId 轮询。
     * </p>
     *
     * @return 202 + { taskId, status, total, statusUrl }
     */
    @PostMapping("/reindex-es")
    @RateLimit(capacity = 1, refillRate = 1, refillPeriod = 300)
    public ResponseEntity<Result<Map<String, Object>>> reindexEs() {
        // /public/** 已被整体放行，权限必须在这里自己校验
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new BusinessException(401, "请先登录");
        }
        if (!"admin".equals(principal.getRole())) {
            log.warn("非管理员尝试重建 ES 索引: userId={}, role={}", principal.getId(), principal.getRole());
            throw new BusinessException("仅管理员可重建搜索索引");
        }

        // 只统计候选文章，受理阶段不碰 ES
        // 阶段 1.5：只问"有多少篇可索引"，具体查哪些文章由文章域自己决定
        long total = contentGateway.countIndexable();

        // 分布式闸门（阶段 2）：多实例下也只有一个能跑；抢不到锁直接拒绝
        String lockToken = lockHelper.tryLock(REINDEX_LOCK_KEY, REINDEX_LOCK_TTL);
        if (lockToken == null) {
            throw new BusinessException("已有搜索索引重建任务正在执行，请稍后再试");
        }

        String taskId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        // 阶段 2：任务快照写 Redis —— 任何实例都能查到同一个任务的进度
        taskStore.create(ES_TASK_NAMESPACE, taskId, Map.of(
                "taskId", taskId,
                "status", "RUNNING",
                "total", total,
                "indexed", 0), ES_TASK_TTL);

        esIndexExecutor.execute(() -> doReindexEs(taskId, total, lockToken));

        log.info("ES 重建任务已受理: taskId={}, total={}, operatorId={}",
                taskId, total, principal.getId());

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Result.success(Map.of(
                "taskId", taskId,
                "status", "RUNNING",
                "total", total,
                "statusUrl", "/public/articles/reindex-es/" + taskId)));
    }

    /**
     * 查询 ES 重建任务进度
     *
     * @param taskId 受理时返回的任务 ID
     * @return 任务状态快照
     */
    @GetMapping("/reindex-es/{taskId}")
    public Result<Map<String, Object>> reindexEsStatus(@PathVariable String taskId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new BusinessException(401, "请先登录");
        }
        if (!"admin".equals(principal.getRole())) {
            throw new BusinessException("仅管理员可查询重建任务");
        }
        Map<String, String> raw = taskStore.get(ES_TASK_NAMESPACE, taskId);
        if (raw == null) {
            throw new BusinessException("任务不存在或已过期");
        }
        return Result.success(TaskView.of(raw));
    }

    /**
     * 执行 ES 重建
     *
     * @param taskId 任务 ID
     * @param total  候选文章总数（用于区分"空库"和"全部失败"）
     */
    private void doReindexEs(String taskId, long total, String lockToken) {
        long start = System.currentTimeMillis();
        try {
            // 查候选 + 批量索引都在文章域内完成
            int indexed = contentGateway.reindexAll();
            // 空库也算成功（原来用 articles.isEmpty() 判断，语义保持不变）
            String status = indexed > 0 || total == 0 ? "SUCCESS" : "FAILED";
            taskStore.update(ES_TASK_NAMESPACE, taskId, Map.of(
                    "status", status,
                    "indexed", indexed,
                    "costMs", System.currentTimeMillis() - start), ES_TASK_TTL);
            log.info("ES 重建完成: taskId={}, indexed={}, cost={}ms",
                    taskId, indexed, System.currentTimeMillis() - start);
        } catch (Exception e) {
            taskStore.update(ES_TASK_NAMESPACE, taskId, Map.of(
                    "status", "FAILED",
                    "error", String.valueOf(e.getMessage())), ES_TASK_TTL);
            log.error("ES 重建任务异常终止: taskId={}", taskId, e);
        } finally {
            // 必须释放锁，否则一次异常之后永远无法再重建（最坏情况等 TTL 30 分钟）
            lockHelper.unlock(REINDEX_LOCK_KEY, lockToken);
        }
    }

    /**
     * 文章详情（文章详情页用）
     *
     * 含作者头像信息；阅读量由内容域旁路自增，无需登录
     *
     *
     * @param id 文章ID（路径参数）
     * @return 公开文章详情
     */
    @GetMapping("/{id}")
    public Result<PublicArticleVO> detail(@PathVariable Long id, HttpServletRequest request) {
        PublicArticleVO vo = contentGateway.getPublicArticle(id);
        if (vo == null) {
            throw new BusinessException("文章不存在或未发布");
        }
        // 阅读量/阅读历史放在缓存方法之外：每次访问都计数，失败不影响详情返回
        Integer views = contentGateway.recordPublicView(id, vo.getTitle(), vo.getCover());
        if (views != null) {
            vo.setViews(views);
        }
        recordAccess(id, request);
        Long userId = null;
        // 获取当前用户ID
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        // 判断当前用户是否登录
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            userId = principal.getId();
            try {
                ArticlefavoritesAndlikeStatusVO status = contentGateway.getArticlefavoritesAndlikeStatus(userId, id);
                vo.setFavorited(status.isFavorited());
                vo.setLiked(status.isLiked());
            } catch (Exception e) {
                log.warn("获取文章点赞收藏状态失败: userId={}, articleId={}", userId, id, e);
            }
        }
        return Result.success(vo);
    }

    /**
     * 记录文章访问日志（访问统计/PV 用）。
     *
     * <p>3G 后公开文章详情由内容域提供、请求仍经过 BFF，因此在这里记录；
     * 失败不影响详情返回（统计是旁路）。</p>
     *
     * @param articleId 文章 ID
     * @param request   HTTP 请求（取 IP/UA/Referer）
     */
    private void recordAccess(Long articleId, HttpServletRequest request) {
        try {
            Long userId = null;
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
                userId = principal.getId();
            }
            accessLogWriter.saveArticleAccess(articleId, userId, request.getRequestURI(),
                    getClientIp(request), request.getHeader("Referer"), request.getHeader("User-Agent"));
        } catch (Exception e) {
            log.warn("记录访问日志失败: articleId={}", articleId, e);
        }
    }

    /**
     * 获取客户端 IP（兼容网关/反向代理）
     *
     * @param request HTTP 请求
     * @return 客户端 IP
     */
    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        } else if (ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }

    /**
     * 点赞文章
     *
     * 需要 JWT 认证，同一用户对同一篇文章只能点赞一次
     *
     *
     * @param id 文章ID（路径参数）
     * @return 操作结果
     */
    @PostMapping("/{id}/like")
    @RateLimit(capacity = 3, refillRate = 2, refillPeriod = 1)
    public Result<Void> like(@PathVariable Long id) {
        contentGateway.likeArticle(id);
        return Result.success();
    }

    /**
     * 收藏/取消收藏文章（toggle 模式）
     *
     * 需要 JWT 认证，已收藏时取消收藏，未收藏时执行收藏
     *
     *
     * @param id 文章ID（路径参数）
     * @return 操作结果，data 为 true=已收藏 / false=已取消
     */
    @PostMapping("/{id}/favorite")
    @RateLimit(capacity = 5, refillRate = 3, refillPeriod = 1)
    public Result<Boolean> favorite(@PathVariable Long id) {
        boolean favorited = contentGateway.favoriteArticle(id);
        return Result.success(favorited);
    }

    /**
     * 取当前登录用户ID；未登录返回 null
     *
     * <p>用于"关注 Tab"组合。公开接口允许匿名访问，所以这里是"null 而不是抛异常"。</p>
     *
     * @return 用户ID或 null
     */
    private Long getCurrentUserIdOrNull() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getId();
        }
        return null;
    }
}
