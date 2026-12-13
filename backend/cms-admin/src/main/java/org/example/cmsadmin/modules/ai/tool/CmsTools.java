package org.example.cmsadmin.modules.ai.tool;

import com.alibaba.fastjson2.JSON;
import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.integration.content.ContentGateway;
import org.example.cmsadmin.modules.article.dto.ArticleStatRowDTO;
import org.example.cmsadmin.modules.article.dto.ArticleStatsDTO;
import org.example.cmsadmin.modules.article.dto.ArticleStatsQuery;
import org.example.cmsadmin.modules.comment.dto.CommentBriefDTO;
import org.example.cmsadmin.integration.interaction.InteractionGateway;
import org.example.cmsadmin.modules.series.dto.SeriesBriefDTO;
import org.example.cmsadmin.modules.tag.dto.TagUsageDTO;
import org.example.cmsadmin.modules.user.dto.UserBriefDTO;
import org.example.cmsadmin.integration.user.UserDomainGateway;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * CMS 工具函数实现 — AI 助手通过 Spring AI ChatClient 自动调用。
 * <p>
 * 所有方法标注 {@link Tool} 注解，由 Spring AI 框架自动扫描注册，
 * 生成 JSON Schema，处理 Function Calling 循环。
 * </p>
 *
 * <h3>设计原则</h3>
 * <ol>
 *   <li>只读查询，绝不修改数据</li>
 *   <li>只返回自己权限范围内的数据</li>
 *   <li>不暴露他人隐私（邮箱、手机、IP、评论内容等）</li>
 * </ol>
 *
 * <h3>阶段 1.4：这个类被彻底改造过</h3>
 * <p>
 * <b>改造前</b>它注入了 9 个依赖，其中 8 个是别的模块的 Mapper：
 * </p>
 * <pre>
 * ArticleService(自己用), ArticleMapper, CommentService, CommentMapper,
 * CategoryMapper, TagMapper, ArticleTagMapper, SeriesMapper, UserMapper
 * </pre>
 * <p>
 * 于是它知道：{@code cms_article} 有 status/views/publish_time 字段、
 * {@code cms_article_tag} 怎么关联、{@code cms_user} 有哪些列，
 * 还要自己拼 {@code new LambdaQueryWrapper<Article>()...last("LIMIT 5")}。
 * 拆服务后这些代码<b>一行都用不了</b>（跨进程拿不到别人的库）。
 * </p>
 * <p>
 * <b>改造后</b>只依赖 6 个模块的 Service 接口，<b>零 entity / 零 mapper / 零 SQL 条件</b>：
 * </p>
 * <pre>
 * ArticleService / CommentService / CategoryService /
 * TagService / SeriesService / UserService
 * </pre>
 * <p>
 * 所有取数都变成业务语义调用，例如：
 * "给我全站文章统计"→ {@code getArticleStats(null)}、
 * "给我文章里各标签用了多少次"→ {@code contentGateway.countTagUsage(ids)}。
 * 拆服务时只需要把这些 Service 接口换成 Feign 实现，这个类的代码不用动。
 * </p>
 */
@Component
@RequiredArgsConstructor
public class CmsTools {

    private final ContentGateway contentGateway;
    private final InteractionGateway interactionGateway;
    private final UserDomainGateway userDomainGateway;

    // ==================== 文章统计 ====================

    @Tool(description = "获取全站文章统计数据：总数、已发布数、草稿数、未发布数")
    public String getArticleStats() {
        ArticleStatsDTO stats = contentGateway.getArticleStats(null);
        return JSON.toJSONString(Map.of(
                "文章总数", stats.getTotal(),
                "已发布", stats.getPublished(),
                "草稿", stats.getDraft(),
                "未发布", stats.getTotal() - stats.getPublished(),
                "范围", "全站"
        ));
    }

    @Tool(description = "获取当前登录用户的文章统计数据：总数、已发布数、草稿数、未发布数")
    public String getMyArticleStats() {
        Long userId = getCurrentUserId();
        if (userId == null) return "{\"error\":\"请先登录\"}";
        ArticleStatsDTO stats = contentGateway.getArticleStats(userId);
        return JSON.toJSONString(Map.of(
                "文章总数", stats.getTotal(),
                "已发布", stats.getPublished(),
                "草稿", stats.getDraft(),
                "未发布", stats.getTotal() - stats.getPublished(),
                "用户ID", userId,
                "范围", "个人"
        ));
    }

    @Tool(description = "按关键词搜索已发布文章，返回匹配的文章标题和ID列表")
    public String searchArticles(String keyword) {
        ArticleStatsQuery query = new ArticleStatsQuery();
        query.setStatus(1);
        query.setKeyword(keyword);
        query.setLimit(5);
        List<Map<String, Object>> items = new ArrayList<>();
        for (ArticleStatRowDTO row : contentGateway.queryArticleStats(query)) {
            items.add(Map.of("ID", row.getId(), "标题", row.getTitle()));
        }
        return JSON.toJSONString(items);
    }

    @Tool(description = "获取最近5篇已发布文章：标题、ID、发布时间")
    public String getRecentArticles() {
        ArticleStatsQuery query = new ArticleStatsQuery();
        query.setStatus(1);
        query.setOrderBy(ArticleStatsQuery.ORDER_BY_PUBLISH_TIME);
        query.setLimit(5);
        List<Map<String, Object>> items = new ArrayList<>();
        for (ArticleStatRowDTO row : contentGateway.queryArticleStats(query)) {
            // publish_time 在 DDL 里允许 NULL（定时发布文章被扫到前、或下架后改回已发布时都可能为空），
            // 直接 .toString() 会 NPE，把整个工具调用打挂 → 上层 catch 伪装成"AI 服务不可用"
            items.add(Map.of(
                    "ID", row.getId(),
                    "标题", row.getTitle(),
                    "时间", row.getPublishTime() != null ? row.getPublishTime().toString() : "未设置"));
        }
        return JSON.toJSONString(items);
    }

    @Tool(description = "获取全站热门文章 Top 5：按阅读量排序，返回标题、ID、阅读量、点赞数")
    public String getHotArticles() {
        ArticleStatsQuery query = new ArticleStatsQuery();
        query.setStatus(1);
        query.setOrderBy(ArticleStatsQuery.ORDER_BY_VIEWS);
        query.setLimit(5);
        List<Map<String, Object>> items = new ArrayList<>();
        for (ArticleStatRowDTO row : contentGateway.queryArticleStats(query)) {
            // views/likes 是 Integer 包装类型：老数据可能为 NULL，Map.of() 不接受 null value（会抛 NPE），
            // 且 JSON 里出现 null 会让模型误读成"数据缺失"，统一兜底为 0
            items.add(Map.of(
                    "ID", row.getId(),
                    "标题", row.getTitle(),
                    "阅读量", row.getViews() != null ? row.getViews() : 0,
                    "点赞数", row.getLikes() != null ? row.getLikes() : 0));
        }
        return JSON.toJSONString(items);
    }

    // ==================== 评论统计 ====================

    @Tool(description = "获取全站评论总数")
    public String getCommentStats() {
        return JSON.toJSONString(Map.of("总数", interactionGateway.countAllComments()));
    }

    // ==================== 分类 / 标签 / 系列 / 评论 ====================

    @Tool(description = "获取当前登录用户的文章分类分布：每个分类的文章数量")
    public String getCategoryDistribution() {
        Long userId = getCurrentUserId();
        if (userId == null) return "{\"error\":\"请先登录\"}";

        ArticleStatsQuery query = new ArticleStatsQuery();
        query.setAuthorId(userId);
        List<ArticleStatRowDTO> rows = contentGateway.queryArticleStats(query);

        // 按分类聚合（categoryId 为 null 归到 0，表示"未分类"）
        Map<Long, Long> countByCat = new HashMap<>();
        for (ArticleStatRowDTO row : rows) {
            Long catId = row.getCategoryId() != null ? row.getCategoryId() : 0L;
            countByCat.merge(catId, 1L, Long::sum);
        }

        // 问分类模块要名字（一次批量）
        Set<Long> realCatIds = new HashSet<>(countByCat.keySet());
        realCatIds.remove(0L);
        Map<Long, String> nameMap = realCatIds.isEmpty()
                ? Collections.emptyMap()
                : contentGateway.getCategoryNames(realCatIds);

        List<Map<String, Object>> items = new ArrayList<>();
        for (Map.Entry<Long, Long> e : countByCat.entrySet()) {
            String name = e.getKey() == 0L ? "未分类" : nameMap.getOrDefault(e.getKey(), "未知");
            items.add(Map.of("分类", name, "数量", e.getValue()));
        }
        // 按数量倒序；用 getOrDefault 兜底，避免取不到 key 时拆箱 NPE 把整个工具调用打挂
        items.sort(Comparator.comparingLong(
                (Map<String, Object> m) -> ((Number) m.getOrDefault("数量", 0L)).longValue()).reversed());
        return JSON.toJSONString(items);
    }

    @Tool(description = "获取当前登录用户的文章标签统计：每个标签的使用次数")
    public String getTagStats() {
        Long userId = getCurrentUserId();
        if (userId == null) return "{\"error\":\"请先登录\"}";

        // 1. 我的文章ID（只要 ID，不查内容）
        List<Long> myArticleIds = contentGateway.getArticleIdsByAuthor(userId);
        if (myArticleIds.isEmpty()) return "[]";

        // 2. 问标签模块要"这些文章里各标签用了多少次"（聚合和排序都在标签域做）
        List<TagUsageDTO> usage = contentGateway.countTagUsage(myArticleIds);
        List<Map<String, Object>> items = new ArrayList<>();
        for (TagUsageDTO u : usage) {
            items.add(Map.of("标签", u.getName(), "数量", u.getCount()));
        }
        return JSON.toJSONString(items);
    }

    @Tool(description = "获取当前登录用户文章的评论概览：总评论数、评论最多的Top5文章标题及评论数")
    public String getCommentOverview() {
        Long userId = getCurrentUserId();
        if (userId == null) return "{\"error\":\"请先登录\"}";

        ArticleStatsQuery query = new ArticleStatsQuery();
        query.setAuthorId(userId);
        List<ArticleStatRowDTO> myArticles = contentGateway.queryArticleStats(query);
        if (myArticles.isEmpty()) {
            return JSON.toJSONString(Map.of("评论总数", 0, "热门文章", List.of()));
        }

        long totalComments = myArticles.stream()
                .mapToLong(a -> a.getCommentCount() != null ? a.getCommentCount() : 0)
                .sum();
        List<Map<String, Object>> top = myArticles.stream()
                .sorted((a, b) -> Integer.compare(
                        b.getCommentCount() != null ? b.getCommentCount() : 0,
                        a.getCommentCount() != null ? a.getCommentCount() : 0))
                .limit(5)
                .map(a -> Map.<String, Object>of(
                        "ID", a.getId(),
                        "标题", a.getTitle(),
                        "评论数", a.getCommentCount() != null ? a.getCommentCount() : 0))
                .toList();
        return JSON.toJSONString(Map.of("评论总数", totalComments, "热门文章", top));
    }

    @Tool(description = "获取当前登录用户创建的系列/专栏列表：系列名称、文章数")
    public String getMySeries() {
        Long userId = getCurrentUserId();
        if (userId == null) return "{\"error\":\"请先登录\"}";

        List<SeriesBriefDTO> list = contentGateway.getSeriesBriefByAuthor(userId);
        List<Map<String, Object>> items = new ArrayList<>();
        for (SeriesBriefDTO s : list) {
            items.add(Map.of(
                    "ID", s.getId(),
                    "标题", s.getTitle(),
                    "文章数", s.getArticleCount() != null ? s.getArticleCount() : 0));
        }
        return JSON.toJSONString(items);
    }

    @Tool(description = "获取当前登录用户文章收到的最新评论提醒：评论者昵称、文章标题、时间、是否为回复。不返回评论内容。")
    public String getRecentComments(Integer limit) {
        Long userId = getCurrentUserId();
        if (userId == null) return "{\"error\":\"请先登录\"}";
        int n = limit != null ? Math.min(limit, 20) : 10;

        // 1. 我的文章ID
        List<Long> myArticleIds = contentGateway.getArticleIdsByAuthor(userId);
        if (myArticleIds.isEmpty()) return "[]";

        // 2. 这些文章下最新的评论（不含 content —— DTO 里就没有这个字段）
        List<CommentBriefDTO> comments = interactionGateway.recentComments(myArticleIds, n);
        if (comments.isEmpty()) return "[]";

        // 3. 批量取文章标题 + 评论者昵称（各一次调用，不循环查）
        Set<Long> articleIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        for (CommentBriefDTO c : comments) {
            if (c.getArticleId() != null) articleIds.add(c.getArticleId());
            if (c.getUserId() != null) userIds.add(c.getUserId());
        }
        Map<Long, String> articleTitleMap = contentGateway.getArticleTitles(articleIds);
        Map<Long, UserBriefDTO> userBriefMap = userDomainGateway.getUserBriefs(userIds).stream()
                .filter(b -> b.getId() != null)
                .collect(java.util.stream.Collectors.toMap(UserBriefDTO::getId, b -> b, (a, b) -> a));

        List<Map<String, Object>> items = new ArrayList<>();
        for (CommentBriefDTO c : comments) {
            UserBriefDTO commenter = userBriefMap.get(c.getUserId());
            String nickname = commenter != null
                    ? (commenter.getNickname() != null ? commenter.getNickname() : commenter.getUsername())
                    : "用户";
            items.add(Map.of(
                    "评论者", nickname,
                    "文章ID", c.getArticleId(),
                    "文章", articleTitleMap.getOrDefault(c.getArticleId(), "未知文章"),
                    "是否回复", c.getParentId() != null,
                    "时间", c.getCreateTime() != null ? c.getCreateTime().toString() : "未知"
            ));
        }
        return JSON.toJSONString(items);
    }

    // ==================== 辅助方法 ====================

    private Long getCurrentUserId() {
        try {
            var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof org.example.cmscommon.web.security.UserPrincipal up) {
                return up.getId();
            }
        } catch (Exception ignored) {}
        return null;
    }
}
