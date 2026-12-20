package org.example.cmscontent.modules.article.service.Impl;

import org.example.cmsadmin.common.result.PageResult;
import org.example.cmscontent.modules.article.service.ArticleSearchService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmscontent.config.ContentOssProperties;
import org.example.cmscontent.config.ContentMqConstants;
import org.example.cmscontent.event.ContentEventPublisher;
import org.example.cmscontent.modules.article.vo.ArticlefavoritesAndlikeStatusVO;
import org.example.cmscontracts.event.ArticleReadEvent;
import org.example.cmscontracts.event.ArticleSnapshotChangedEvent;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.result.Result;
import org.example.cmscontracts.event.LikeMessage;
import org.example.cmscontent.modules.article.dto.My_ArticleQueryParam;
import org.example.cmscontent.modules.tag.service.TagService;
import org.example.cmscontent.modules.tag.dto.TagBriefDTO;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.core.Authentication;
import org.example.cmscontent.modules.article.dto.ArticleBriefDTO;
import org.example.cmscontent.modules.article.dto.ArticleDraftParam;
import org.example.cmscontent.modules.article.dto.ArticlePublishResultDTO;
import org.example.cmscontent.modules.article.dto.ArticleCardDTO;
import org.example.cmscontent.modules.article.dto.ArticleContentDTO;
import org.example.cmscontent.modules.article.dto.ArticleQueryParam;
import org.example.cmscontent.modules.article.dto.ArticleSitemapDTO;
import org.example.cmscontent.modules.article.dto.ArticleStatRowDTO;
import org.example.cmscontent.modules.article.dto.ArticleStatsDTO;
import org.example.cmscontent.modules.article.dto.DashboardContentStatsDTO;
import org.example.cmscontent.modules.article.dto.EditorArticleStatsDTO;
import org.example.cmscontent.modules.article.dto.ArticleStatsQuery;
import org.example.cmscontent.modules.article.dto.ArticleSummaryContextDTO;
import org.example.cmscontent.modules.article.entity.Article;
import org.example.cmscontent.modules.article.entity.ArticleFavorite;
import org.example.cmscontent.modules.article.entity.ArticleLike;
import org.example.cmscontent.modules.article.mapper.ArticleFavoriteMapper;
import org.example.cmscontent.modules.article.mapper.ArticleLikeMapper;
import org.example.cmscontent.modules.article.mapper.ArticleMapper;
import org.example.cmscontent.modules.article.service.ArticleService;
import org.example.cmscontent.modules.article.service.ArticleVersionService;
import org.example.cmscontent.modules.article.vo.ArticleVO;
import org.example.cmscontent.modules.article.dto.PublicArticleQueryParam;
import org.example.cmscontent.modules.article.vo.PublicArticleVO;
import org.example.cmscontent.modules.article.vo.TopAuthorVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.context.SecurityContextHolder;
import org.example.cmscommon.web.security.UserPrincipal;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ArticleServiceImpl extends ServiceImpl<ArticleMapper, Article> implements ArticleService {

    private final ArticleMapper articleMapper;
    private final ArticleLikeMapper articleLikeMapper;
    private final ArticleFavoriteMapper articleFavoriteMapper;
    private final RabbitTemplate rabbitTemplate;
    private final ContentEventPublisher eventPublisher;
    private final TagService tagService;
    private final ArticleSearchService articleSearchService;

    /**
     * 版本服务（阶段 1.5 新增）。
     * <p>草稿保存/发布时要打版本快照，原来由 BFF 调，
     * 现在属于"写文章"的一部分，收进文章域。</p>
     */
    private final ArticleVersionService articleVersionService;

    /**
     * 分页查询文章列表
     * @param param
     * @return
     */
    private IPage<ArticleVO> pageArticlesRaw(ArticleQueryParam param) {
        // 获取当前登录用户角色
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String role = "";
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal) {
            role = ((UserPrincipal) authentication.getPrincipal()).getRole();
        }
        // 普通用户只能看到已发布的文章（status=1），强制覆盖查询条件
        if (!"admin".equals(role)) {
            param.setStatus(1);
        }
        Page<Article> page = new Page<>(param.getPageNum(), param.getPageSize());
        return articleMapper.selectArticleVOPage(page, param);
    }

    /**
     * 根据ID查询文章
     *
     * <p>管理端详情读取，只返回当前阅读量，不自增。</p>
     *
     * @param id
     * @return
     */
    @Override
    public ArticleVO getArticle(Long id) {

        ArticleVO articleVO = articleMapper.selectArticleDetail(id);
        if (articleVO == null) {
            throw new BusinessException("文章不存在");
        }
        return articleVO;
    }

    //     以下是我的文章模块页面代码
    /**
     * 获取当前用户发布的文章列表
     * @param param
     * @return
     */
    private IPage<ArticleVO> pageMy_ArticlesRaw(My_ArticleQueryParam param) {
        // 获取当前登录用户ID
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            throw new BusinessException("用户未登录");
        }
        Long userId = ((UserPrincipal) authentication.getPrincipal()).getId();

        Page<Article> page = new Page<>(param.getPageNum(), param.getPageSize());
        // 直接使用自定义 Mapper 方法
        return articleMapper.selectMyArticles(page, param, userId);
    }

    @Override
    @Transactional
    @CacheEvict(value = "articleDetail", key = "#articleId")
    public void likeArticle(Long articleId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            throw new BusinessException("用户未登录");
        }
        UserPrincipal liker = (UserPrincipal) authentication.getPrincipal();

        Article article = getById(articleId);
        // 与收藏接口保持一致：草稿/已下架文章不允许点赞，
        // 否则公开详情接口看不到的文章仍能被直接调用点赞并产生通知。
        if (article == null || article.getStatus() == null || article.getStatus() != 1) {
            throw new BusinessException("文章不存在或未发布");
        }

        // toggle 模式：已点赞则取消，未点赞则点赞
        //
        // ⚠️ 这里不能用 selectCount 判断"是否已点赞"再 insert —— 那是 check-then-act 竞态：
        //    两个并发请求都读到 count=0 → 都执行 insert → 唯一约束 uk_article_user 挡住第二个
        //    → DuplicateKeyException 冒泡成 500「系统内部错误」。
        //    更糟的是：用户的点赞其实成功了（另一个请求写入的），看到 500 以为失败，
        //    再点一次会走"取消点赞"分支，把点赞又取消了。
        //
        // 改用 DELETE 的受影响行数当"锁"：DELETE 是原子的，两个并发请求只有一个能删到行。
        //    删到 > 0 → 之前是已点赞 → 本次是取消
        //    删到 = 0 → 之前没点赞 → 本次是点赞
        // 这个判断由数据库的行锁保证，比应用层加锁可靠（多实例部署同样成立）。
        int deleted = articleLikeMapper.delete(new LambdaQueryWrapper<ArticleLike>()
                .eq(ArticleLike::getArticleId, articleId)
                .eq(ArticleLike::getUserId, liker.getId()));

        if (deleted > 0) {
            // 取消点赞：原子 SQL 防并发，GREATEST 保证不小于 0
            articleMapper.update(null, new LambdaUpdateWrapper<Article>()
                    .eq(Article::getId, articleId)
                    .setSql("likes = GREATEST(likes - 1, 0)"));

            // 取消点赞也发消息，消费者端会删除对应通知（非自己的文章才需要）
            if (!liker.getId().equals(article.getAuthorId())) {
                LikeMessage unlikeMsg = new LikeMessage();
                unlikeMsg.setArticleId(articleId);
                unlikeMsg.setLikerUserId(liker.getId());
                unlikeMsg.setAuthorUserId(article.getAuthorId());
                unlikeMsg.setUnlike(true);
                rabbitTemplate.convertAndSend(ContentMqConstants.LIKE_EXCHANGE, ContentMqConstants.LIKE_ROUTING_KEY, unlikeMsg);
            }
            return;
        }

        ArticleLike like = new ArticleLike();
        like.setArticleId(articleId);
        like.setUserId(liker.getId());
        like.setCreateTime(java.time.LocalDateTime.now());
        try {
            articleLikeMapper.insert(like);
        } catch (DuplicateKeyException e) {
            // 漏网之鱼：两个请求都没删到行（都判定为"未点赞"），然后都去 insert。
            // 唯一约束会挡住后来者。这里不尝试"补偿"计数 —— 整个方法在 @Transactional 里，
            // 抛异常会让本次事务回滚，它那条 likes+1 一并撤销，最终计数仍然正确。
            throw new BusinessException("操作过于频繁，请稍后重试");
        } catch (ConcurrencyFailureException e) {
            // 并发下更常见的其实是死锁：两个请求都「删自己的行 + 插自己的行 + 更新同一篇文章的 likes」，
            // 加锁顺序交叉就形成循环等待，MySQL 主动回滚其中一方并抛
            //   MySQLTransactionRollbackException: Deadlock found when trying to get lock
            // 死锁是并发系统的正常现象（不是代码写错了），无法根除，只能：
            //   ① 让牺牲的那一方给出明确、可行动的提示（而不是 500「系统内部错误」）
            //   ② 事务已回滚，数据一致，用户重试即可成功
            // 注意 catch 的是 ConcurrencyFailureException 而不是更具体的 CannotAcquireLockException，
            // 这样死锁（DeadlockLoserDataAccessException）和锁等待超时都能覆盖。
            log.warn("点赞遇到并发冲突（死锁/锁等待），已回滚: articleId={}, userId={}", articleId, liker.getId(), e);
            throw new BusinessException("操作过于频繁，请稍后重试");
        }

        // 点赞：原子 SQL 自增，避免读-改-写竞态
        articleMapper.update(null, new LambdaUpdateWrapper<Article>()
                .eq(Article::getId, articleId)
                .setSql("likes = likes + 1"));

        if (!liker.getId().equals(article.getAuthorId())) {
            LikeMessage message = new LikeMessage();
            message.setArticleId(articleId);
            message.setLikerUserId(liker.getId());
            message.setLikerNickname(liker.getNickname());
            message.setAuthorUserId(article.getAuthorId());
            message.setArticleTitle(article.getTitle());
            rabbitTemplate.convertAndSend(ContentMqConstants.LIKE_EXCHANGE, ContentMqConstants.LIKE_ROUTING_KEY, message);
        }
    }

    // ==================== 用户端公开 API ====================

    /**
     * 用户端分页查询已发布文章
     * <p>
     * 仅返回 status=1（已发布）的文章，不区分登录状态。
     * 作者过滤通过 {@code authorIds} 显式传入（"关注 Tab" 由 API/BFF 层翻译后传进来），
     * 本方法<b>不读 SecurityContext 推断业务语义</b>，也不碰交互域的表。
     * </p>
     *
     * @param param     用户端查询参数（keyword、categoryId、分页、orderBy）
     * @param authorIds 作者ID过滤集合；null 表示不按作者过滤
     * @return 公开文章分页结果
     */
    private IPage<PublicArticleVO> pagePublicArticlesRaw(PublicArticleQueryParam param, List<Long> authorIds) {
        Page<Article> page = new Page<>(param.getPageNum(), param.getPageSize());
        IPage<PublicArticleVO> result = articleMapper.selectPublicArticles(page, param, authorIds);
        // 批量加载标签
        if (result.getRecords() != null) {
            enrichTags(result.getRecords());
        }
        return result;
    }

    /**
     * 用户端查询文章详情（含作者头像）
     * <p>
     * 结果缓存 10 分钟。本方法保持纯读：阅读量自增与阅读历史事件由
     * {@link #recordPublicView(Long, String, String)} 在缓存之外旁路完成，
     * 否则缓存命中时不会自增、返回的 views 也永远是自增前的旧值。
     * 缓存 key 为文章 ID，点赞/收藏/更新文章时自动清除。
     * sync = true 防止缓存击穿，同时阻止同 ID 并发穿透
     * </p>
     *
     * @param id 文章ID
     * @return 公开文章详情，文章不存在时返回 null（由 Controller 统一抛异常）
     */
    @Override
    @Cacheable(value = "articleDetail", key = "#id", sync = true)
    public PublicArticleVO getPublicArticle(Long id) {
        PublicArticleVO vo = articleMapper.selectPublicArticleDetail(id);
        if (vo != null) {
            // 阶段 1.5：改用 TagService 的 brief 接口，只拿 id + name
            // （原来的 getTagsByArticleId 返回 List<Tag> 实体，会把标签表的
            //   createTime / deleted 等字段也带进文章模块）
            List<TagBriefDTO> tags = tagService
                    .getTagsByArticleIds(Collections.singletonList(id))
                    .getOrDefault(id, Collections.emptyList());
            if (!tags.isEmpty()) {
                vo.setTags(tags.stream().map(TagBriefDTO::getName).collect(Collectors.toList()));
                vo.setTagIds(tags.stream().map(TagBriefDTO::getId).collect(Collectors.toList()));
            }

        }
        // 返回 null 而非抛异常：让 sync 锁保护并发穿透（多个请求查同一不存在ID时只查一次DB）
        return vo;
    }

    /**
     * 记录一次公开文章阅读：自增阅读量并写阅读历史 outbox 事件
     * <p>
     * 由 BFF 在读取详情缓存之后调用，保证每次访问都计数，而不是只在缓存未命中时计数。
     * 返回自增后的阅读量；文章不存在或未发布（并发下架）时返回 null。
     * 标题/封面由 BFF 从刚读取的详情快照传入，作为阅读历史记录。
     * </p>
     */
    @Override
    public Integer recordPublicView(Long id, String title, String cover) {
        int updated = articleMapper.incrementPublicViews(id);
        if (updated == 0) {
            return null;
        }
        Integer views = articleMapper.selectViews(id);
        Long userId = null;
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof UserPrincipal) {
                userId = ((UserPrincipal) auth.getPrincipal()).getId();
                eventPublisher.publish(
                        "ARTICLE_READ",
                        ContentMqConstants.ARTICLE_READ_EXCHANGE,
                        ContentMqConstants.ARTICLE_READ_ROUTING_KEY,
                        new ArticleReadEvent(userId, id, title, cover, System.currentTimeMillis()));
            }
        } catch (Exception e) {
            // 阅读事件在独立短事务中写入；失败不回滚已提交的阅读量
            log.warn("发布文章阅读事件失败: articleId={}, userId={}", id, userId, e);
        }
        return views;
    }

    /**
     * 查询热门文章 Top10（按阅读量降序）
     * <p>
     * 结果缓存 30 分钟，热门文章读多写少，缓存可大幅减少数据库压力
     * </p>
     *
     * @return 热门文章列表
     */
    @Override
    @Cacheable(value = "hotArticles", key = "'top10'")
    public List<PublicArticleVO> getHotArticles() {
        List<PublicArticleVO> list = articleMapper.selectHotArticles();
        enrichTags(list);
        return list;
    }

    /**
     * 查询活跃作者 Top10（按已发布文章数降序）
     * <p>
     * 结果缓存 1 小时，作者榜变动频率低，缓存可减少数据库查询
     * </p>
     *
     * @return 活跃作者列表
     */
    @Override
    @Cacheable(value = "topAuthors", key = "'top10'")
    public List<TopAuthorVO> getTopAuthors() {
        return articleMapper.selectTopAuthors();
    }

    /**
     * 收藏/取消收藏文章（toggle 模式）
     * <p>
     * 根据当前用户是否已收藏该文章决定行为：
     * <ul>
     *   <li>未收藏 → 插入收藏记录，文章 favorites+1</li>
     *   <li>已收藏 → 删除收藏记录，文章 favorites-1</li>
     * </ul>
     * </p>
     *
     * @param articleId 文章ID
     * @return true=已收藏（当前状态），false=已取消收藏
     * @throws BusinessException 用户未登录或文章不存在时抛出
     */
    @Override
    @Transactional
    @CacheEvict(value = "articleDetail", key = "#articleId")
    public boolean favoriteArticle(Long articleId) {
        // 获取当前登录用户
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            throw new BusinessException("用户未登录");
        }
        UserPrincipal currentUser = (UserPrincipal) authentication.getPrincipal();

        // 校验文章存在且已发布
        Article article = getById(articleId);
        if (article == null || article.getStatus() != 1) {
            throw new BusinessException("文章不存在或未发布");
        }

        // 检查-再使用 会是竞态（同 likeArticle 的注释）：
        // 两个并发"收藏"请求都读到 count=0 → 都 insert → 唯一约束挡下第二个 → 500。
        // 改用 DELETE 的受影响行数判断，由数据库行锁保证原子性。
        int deleted = articleFavoriteMapper.delete(
                new LambdaQueryWrapper<ArticleFavorite>()
                        .eq(ArticleFavorite::getArticleId, articleId)
                        .eq(ArticleFavorite::getUserId, currentUser.getId()));

        if (deleted > 0) {
            // 之前已收藏 → 本次是取消收藏（原子 SQL 防止并发）
            articleMapper.update(null, new LambdaUpdateWrapper<Article>()
                    .eq(Article::getId, articleId)
                    .setSql("favorites = GREATEST(favorites - 1, 0)"));
            return false;
        } else {
            // 之前未收藏 → 本次是收藏（原子 SQL 自增）
            ArticleFavorite favorite = new ArticleFavorite();
            favorite.setArticleId(articleId);
            favorite.setUserId(currentUser.getId());
            favorite.setCreateTime(LocalDateTime.now());
            try {
                articleFavoriteMapper.insert(favorite);
            } catch (DuplicateKeyException e) {
                // 并发对手抢先插入；本次事务回滚即可，不能把原始异常抛给用户
                throw new BusinessException("操作过于频繁，请稍后重试");
            } catch (ConcurrencyFailureException e) {
                // 同 likeArticle：并发下的死锁/锁等待超时，回滚后给出可行动的提示
                log.warn("收藏遇到并发冲突（死锁/锁等待），已回滚: articleId={}, userId={}",
                        articleId, currentUser.getId(), e);
                throw new BusinessException("操作过于频繁，请稍后重试");
            }
            articleMapper.update(null, new LambdaUpdateWrapper<Article>()
                    .eq(Article::getId, articleId)
                    .setSql("favorites = favorites + 1"));
            return true;
        }
    }

    /**
     * 批量加载文章的内容标签
     * <p>
     * 阶段 1.3b：这里【不再】自己查 {@code cms_article_tag} 和 {@code cms_tag}。
     * 关联表和标签表都归标签模块所有，所以改成一次调用
     * {@code tagService.getTagsByArticleIds(...)}，拿回"文章ID → 标签简表"的映射。
     * 方法语义、调用方、以及"两次查询无 N+1"的性能特征都没有改变。
     * </p>
     *
     * @param vos 文章 VO 列表（原地修改）
     */
    @Override
    public void enrichTags(List<PublicArticleVO> vos) {
        if (vos == null || vos.isEmpty()) return;

        // 1. 收集所有文章ID
        List<Long> articleIds = vos.stream()
                .map(PublicArticleVO::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        if (articleIds.isEmpty()) return;

        // 2. 问标签模块要"每篇文章的标签"（标签模块内部做两次批量查询）
        Map<Long, List<TagBriefDTO>> articleTagMap = tagService.getTagsByArticleIds(articleIds);
        if (articleTagMap.isEmpty()) return;

        // 3. 回填到每个 VO
        for (PublicArticleVO vo : vos) {
            List<TagBriefDTO> tags = articleTagMap.get(vo.getId());
            if (tags != null && !tags.isEmpty()) {
                vo.setTagIds(tags.stream().map(TagBriefDTO::getId).collect(Collectors.toList()));
                vo.setTags(tags.stream().map(TagBriefDTO::getName).collect(Collectors.toList()));
            }
        }
    }

    /**
     * 清理文章的所有标签关联并更新标签计数
     * <p>
     * 等价于 syncArticleTags(articleId, emptyList())，
     * 保留此方法是为了方法名自文档化（deleteArticle 调用时更语义清晰）。
     * </p>
     *
     * @param articleId 文章ID
     */
    @Override
    public void cleanupArticleTags(Long articleId) {
        tagService.syncArticleTags(articleId, Collections.emptyList());
    }

    /**
     * 同步文章标签关联（全量替换 + 批量操作 + 事务）
     * <p>
     * 阶段 1.3b：具体逻辑已搬到 {@code TagServiceImpl.syncArticleTags} ——
     * 它维护的是 {@code cms_article_tag} 关联表和 {@code cms_tag.article_count}
     * 冗余字段，两张表都归标签域。这里保留接口是为了不破坏 {@code ArticleService}
     * 的对外契约（控制器仍在调它），只是把实现委托出去。
     * </p>
     *
     * @param articleId 文章ID
     * @param tagIds    标签ID列表（非 null，空列表表示清空）
     */
    @Override
    public void syncArticleTags(Long articleId, List<Long> tagIds) {
        tagService.syncArticleTags(articleId, tagIds);
    }

    // ==================================================================
    // 供其他模块调用的接口实现（阶段 1.2 / 1.3）
    // ==================================================================

    /**
     * {@inheritDoc}
     *
     * <p>用 {@code count} 而不是 {@code exists}：MyBatis-Plus 没有现成的 exists，
     * count 走的是覆盖索引（idx_category），代价与 exists 相当。</p>
     */
    @Override
    public boolean hasArticlesInCategory(Long categoryId) {
        return articleMapper.countByCategoryId(categoryId) > 0;
    }

    /**
     * {@inheritDoc}
     *
     * <p>只查 4 个字段，不查 content / summary 等大字段，也不 JOIN 标签。</p>
     */
    @Override
    public ArticleBriefDTO getArticleBrief(Long articleId) {
        if (articleId == null) {
            return null;
        }
        Article article = articleMapper.selectById(articleId);
        return article != null ? toBrief(article) : null;
    }

    /**
     * {@inheritDoc}
     *
     * <p>实现是<b>一次</b> {@code selectBatchIds}，而不是循环调单个方法 ——
     * 这正是这个接口存在的意义。拆服务后它就是"一次 HTTP 带一批 ID"。</p>
     */
    @Override
    public Map<Long, ArticleBriefDTO> getArticleBriefs(Collection<Long> articleIds) {
        if (articleIds == null || articleIds.isEmpty()) {
            // 返回空 Map 而不是 null：调用方可以直接 get()/getOrDefault()，不用判空
            return Collections.emptyMap();
        }
        Set<Long> idSet = articleIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (idSet.isEmpty()) {
            return Collections.emptyMap();
        }
        // 只用 4 个字段，所以显式指定 select 列。
        // 注意：不能用 selectBatchIds —— 它会 SELECT *（含 content 正文），
        // 实测 general log 抓到过：为一个系列页把每篇文章的 HTML 正文都拉回来。
        return selectBriefRows(idSet).stream()
                .collect(Collectors.toMap(Article::getId, this::toBrief));
    }

    /**
     * 按 ID 批量查文章，且<b>只取精简信息需要的 4 列</b>
     *
     * <p>
     * 为什么不用 {@code articleMapper.selectBatchIds(ids)}：它生成的是
     * {@code SELECT <所有列>}，会把 {@code content}（文章正文 HTML）、
     * {@code content_markdown}、{@code ai_risk} 等大字段一并查出来。
     * 一个 20 篇的系列页就等于白传 20 份正文。
     * </p>
     *
     * <p>
     * 实测依据（MySQL general_log）：
     * {@code SELECT id,title,summary,summary_ai,content,content_markdown,... FROM cms_article}
     * </p>
     *
     * @param ids 文章ID集合（非空）
     * @return 只填了 id / title / authorId / status 四个字段的实体列表
     */
    private List<Article> selectBriefRows(Collection<Long> ids) {
        return articleMapper.selectList(new LambdaQueryWrapper<Article>()
                .select(Article::getId, Article::getTitle, Article::getAuthorId, Article::getStatus)
                .in(Article::getId, ids));
    }

    /**
     * Article 实体 → 精简信息 DTO
     * <p>抽出来给 {@code getArticleBrief} 和 {@code getArticleBriefs} 共用，
     * 避免两处字段映射写得不一致（这是很典型的一类隐性 bug）。</p>
     *
     * @param article 文章实体
     * @return 精简信息
     */
    private ArticleBriefDTO toBrief(Article article) {
        ArticleBriefDTO brief = new ArticleBriefDTO();
        brief.setId(article.getId());
        brief.setTitle(article.getTitle());
        brief.setAuthorId(article.getAuthorId());
        brief.setStatus(article.getStatus());
        return brief;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Long, String> getArticleTitles(Collection<Long> articleIds) {
        if (articleIds == null || articleIds.isEmpty()) {
            // 返回空 Map 而不是 null：调用方可以直接 getOrDefault / stream，不用判空
            return Collections.emptyMap();
        }
        // 同理：只要 id + title，不要让 selectBatchIds 把正文也查出来
        return selectBriefRows(articleIds).stream()
                .collect(Collectors.toMap(Article::getId, Article::getTitle));
    }


    // ==================================================================
    // 供 AI 助手等统计场景调用（阶段 1.4）
    // ==================================================================

    /**
     * {@inheritDoc}
     *
     * <p>注意三点：
     * <ol>
     *   <li>逻辑删除由 {@code @TableLogic} 自动加 {@code deleted=0}，不用手写</li>
     *   <li>三次 count 各建一个 wrapper —— LambdaQueryWrapper 是可变对象，
     *       复用会互相污染条件</li>
     *   <li>只用 {@code selectCount}，不会把文章内容查出来</li>
     * </ol>
     * </p>
     */
    @Override
    public ArticleStatsDTO getArticleStats(Long authorId) {
        ArticleStatsDTO dto = new ArticleStatsDTO();
        dto.setTotal(countArticles(authorId, null));
        dto.setPublished(countArticles(authorId, 1));
        dto.setDraft(countArticles(authorId, 0));
        return dto;
    }

    /**
     * 按 authorId/status 数文章
     *
     * @param authorId 作者ID，null=全站
     * @param status   状态，null=不筛
     * @return 条数
     */
    private long countArticles(Long authorId, Integer status) {
        LambdaQueryWrapper<Article> wrapper = new LambdaQueryWrapper<>();
        if (authorId != null) {
            wrapper.eq(Article::getAuthorId, authorId);
        }
        if (status != null) {
            wrapper.eq(Article::getStatus, status);
        }
        Long count = articleMapper.selectCount(wrapper);
        return count != null ? count : 0L;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * 两个实现要点：
     * <ul>
     *   <li><b>显式 select 8 列</b>：统计只需要计量字段，绝不能把 {@code content}
     *       正文查出来（见 CLAUDE.md 第 31 条 / G32）</li>
     *   <li><b>LIMIT 用夹过的值</b>：{@link ArticleStatsQuery#effectiveLimit()}
     *       保证落在 [1, MAX_LIMIT]，避免调用方传个巨大值把表拉空</li>
     * </ul>
     * </p>
     */
    @Override
    public List<ArticleStatRowDTO> queryArticleStats(ArticleStatsQuery query) {
        if (query == null) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<Article> wrapper = new LambdaQueryWrapper<Article>()
                .select(Article::getId, Article::getTitle, Article::getStatus,
                        Article::getCategoryId, Article::getCommentCount,
                        Article::getViews, Article::getLikes, Article::getPublishTime);

        if (query.getAuthorId() != null) {
            wrapper.eq(Article::getAuthorId, query.getAuthorId());
        }
        if (query.getStatus() != null) {
            wrapper.eq(Article::getStatus, query.getStatus());
        }
        if (query.getKeyword() != null && !query.getKeyword().isBlank()) {
            String kw = query.getKeyword().trim();
            wrapper.and(w -> w.like(Article::getTitle, kw).or().like(Article::getContent, kw));
        }
        if (ArticleStatsQuery.ORDER_BY_VIEWS.equals(query.getOrderBy())) {
            wrapper.orderByDesc(Article::getViews);
        } else if (ArticleStatsQuery.ORDER_BY_PUBLISH_TIME.equals(query.getOrderBy())) {
            wrapper.orderByDesc(Article::getPublishTime);
        }
        // effectiveLimit() 返回 int 且在 [1,500]，拼进 SQL 无注入风险
        wrapper.last("LIMIT " + query.effectiveLimit());

        return articleMapper.selectList(wrapper).stream()
                .map(this::toStatRow)
                .collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> getArticleIdsByAuthor(Long authorId) {
        if (authorId == null) {
            return Collections.emptyList();
        }

        // 只查 id 一列
        return articleMapper.selectList(new LambdaQueryWrapper<Article>()
                        .select(Article::getId)
                        .eq(Article::getAuthorId, authorId))
                .stream()
                .map(Article::getId)
                .collect(Collectors.toList());
    }


    /**
     * {@inheritDoc}
     */
    @Override
    public DashboardContentStatsDTO getDashboardContentStats(Long authorId) {
        DashboardContentStatsDTO dto = new DashboardContentStatsDTO();
        if (authorId == null) {
            dto.setTotalArticles(articleMapper.countAllForDashboard());
            dto.setArticleTrend(articleMapper.selectLast7DaysCreatedTrend());
            dto.setArticleIds(Collections.emptyList());
        } else {
            ArticleStatsDTO stats = getArticleStats(authorId);
            dto.setTotalArticles(stats.getTotal());
            dto.setArticleTrend(articleMapper.selectLast7DaysCreatedTrendByAuthor(authorId));
            dto.setArticleIds(getArticleIdsByAuthor(authorId));
        }
        return dto;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public EditorArticleStatsDTO getEditorArticleStats(Long authorId) {
        EditorArticleStatsDTO dto = new EditorArticleStatsDTO();
        ArticleStatsDTO stats = getArticleStats(authorId);
        dto.setArticleCount(stats.getTotal());
        dto.setMonthlyCount(articleMapper.countMonthlyByAuthor(authorId));
        dto.setTotalViews(articleMapper.sumViewsByAuthor(authorId));
        dto.setTrend(articleMapper.selectLast7DaysCreatedTrendByAuthor(authorId));
        dto.setCategoryDistribution(articleMapper.selectCategoryDistributionByAuthor(authorId));
        dto.setTopArticles(articleMapper.selectTopArticlesByAuthor(authorId));
        return dto;
    }

    /**
     * Article 实体 → 统计行 DTO
     *
     * @param article 只填了 8 个字段的实体
     * @return 统计行
     */
    private ArticleStatRowDTO toStatRow(Article article) {
        ArticleStatRowDTO row = new ArticleStatRowDTO();
        row.setId(article.getId());
        row.setTitle(article.getTitle());
        row.setStatus(article.getStatus());
        row.setCategoryId(article.getCategoryId());
        row.setCommentCount(article.getCommentCount());
        row.setViews(article.getViews());
        row.setLikes(article.getLikes());
        row.setPublishTime(article.getPublishTime());
        return row;
    }

    /**
     * {@inheritDoc}
     *
     * <p>只查 4 列（id/title/content/content_markdown），不查 summary、
     * 审计字段、统计字段。</p>
     */
    @Override
    public ArticleContentDTO getArticleContent(Long articleId) {
        if (articleId == null) {
            return null;
        }
        List<Article> rows = articleMapper.selectList(new LambdaQueryWrapper<Article>()
                .select(Article::getId, Article::getTitle,
                        Article::getContent, Article::getContentMarkdown)
                .eq(Article::getId, articleId));
        if (rows.isEmpty()) {
            return null;
        }
        return toContent(rows.get(0));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void updateAiRisk(Long articleId, String aiRisk) {
        if (articleId == null || aiRisk == null) {
            return;
        }
        articleMapper.update(null, new LambdaUpdateWrapper<Article>()
                .eq(Article::getId, articleId)
                .set(Article::getAiRisk, aiRisk));
    }

    /**
     * {@inheritDoc}
     *
     * <p>只查 id + content，不含标题/摘要/审计字段。</p>
     */
    @Override
    public List<ArticleContentDTO> listIndexableArticles() {
        return articleMapper.selectList(new LambdaQueryWrapper<Article>()
                        .select(Article::getId, Article::getContent)
                        .eq(Article::getStatus, 1)
                        .isNotNull(Article::getContent))
                .stream()
                .map(this::toContent)
                .collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ArticleSitemapDTO> listSitemapEntries() {
        return articleMapper.selectList(new LambdaQueryWrapper<Article>()
                        .select(Article::getId, Article::getPublishTime)
                        .eq(Article::getStatus, 1)
                        .orderByDesc(Article::getPublishTime))
                .stream()
                .map(a -> {
                    ArticleSitemapDTO dto = new ArticleSitemapDTO();
                    dto.setId(a.getId());
                    dto.setPublishTime(a.getPublishTime());
                    return dto;
                })
                .collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ArticleCardDTO> getRecommendCards(Collection<Long> articleIds) {
        if (articleIds == null || articleIds.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> idSet = articleIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (idSet.isEmpty()) {
            return Collections.emptyList();
        }
        return articleMapper.selectList(new LambdaQueryWrapper<Article>()
                        .select(Article::getId, Article::getTitle, Article::getSummary,
                                Article::getCover, Article::getPublishTime)
                        .in(Article::getId, idSet))
                .stream()
                .map(a -> {
                    ArticleCardDTO card = new ArticleCardDTO();
                    card.setId(a.getId());
                    card.setTitle(a.getTitle());
                    card.setSummary(a.getSummary());
                    card.setCover(a.getCover());
                    card.setPublishTime(a.getPublishTime());
                    return card;
                })
                .collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    private IPage<PublicArticleVO> pageByTagRaw(int pageNum, int pageSize, Long tagId) {
        return articleMapper.selectByTag(new Page<>(pageNum, pageSize), tagId);
    }

    /**
     * {@inheritDoc}
     *
     * <p>用 {@code set} 而不是 {@code setSql}，但<b>不用</b>
     * {@code updateById(entity)} —— 后者会跳过 null 字段，
     * 导致"回滚到一个 markdown 为空的旧版本"时旧值残留。</p>
     */
    @Override
    @Transactional
    public void restoreVersionContent(Long articleId, String title, String content, String contentMarkdown) {
        if (articleId == null) {
            return;
        }
        articleMapper.update(null, new LambdaUpdateWrapper<Article>()
                .eq(Article::getId, articleId)
                .set(Article::getTitle, title)
                .set(Article::getContent, content != null ? content : "")
                .set(Article::getContentMarkdown, contentMarkdown != null ? contentMarkdown : ""));
        publishArticleSnapshot(articleMapper.selectById(articleId));
    }

    /**
     * Article 实体 → 内容快照 DTO
     *
     * @param article 文章实体（可能只填了部分字段）
     * @return 内容快照
     */
    private ArticleContentDTO toContent(Article article) {
        ArticleContentDTO dto = new ArticleContentDTO();
        dto.setId(article.getId());
        dto.setTitle(article.getTitle());
        dto.setContent(article.getContent());
        dto.setContentMarkdown(article.getContentMarkdown());
        return dto;
    }
    // ==================================================================
    // 供 BFF 的分页查询（阶段 1.10 第二批）
    // 三个方法都是薄封装：分页条件怎么拼、VO 怎么填，都留在文章域
    // ==================================================================

    /**
     * {@inheritDoc}
     */
    private IPage<PublicArticleVO> pageDraftsByAuthorRaw(int pageNum, int pageSize, Long authorId) {
        return articleMapper.selectDraftsByAuthor(new Page<>(pageNum, pageSize), authorId);
    }

    /**
     * {@inheritDoc}
     */
    private IPage<PublicArticleVO> pagePublicByAuthorRaw(int pageNum, int pageSize, Long authorId) {
        return articleMapper.selectPublicArticlesByAuthor(new Page<>(pageNum, pageSize), authorId);
    }

    /**
     * {@inheritDoc}
     */
    private IPage<PublicArticleVO> pageFavoritesRaw(int pageNum, int pageSize, Long userId) {
        return articleMapper.selectFavoriteArticles(new Page<>(pageNum, pageSize), userId);
    }
    /**
     * {@inheritDoc}
     *
     * <p>只查 4 列：id / content / summary / summary_ai。
     * 摘要是"从正文生成一句话"，不需要作者、分类、统计这些字段。</p>
     */
    @Override
    public ArticleSummaryContextDTO getSummaryContext(Long articleId) {
        if (articleId == null) {
            return null;
        }
        List<Article> rows = articleMapper.selectList(new LambdaQueryWrapper<Article>()
                .select(Article::getId, Article::getContent,
                        Article::getSummary, Article::getSummaryAi)
                .eq(Article::getId, articleId));
        if (rows.isEmpty()) {
            return null;
        }
        Article a = rows.get(0);
        ArticleSummaryContextDTO dto = new ArticleSummaryContextDTO();
        dto.setId(a.getId());
        dto.setContent(a.getContent());
        dto.setSummary(a.getSummary());
        dto.setSummaryAi(a.getSummaryAi());
        return dto;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void updateAiSummary(Long articleId, String summary) {
        if (articleId == null || summary == null) {
            return;
        }
        articleMapper.update(null, new LambdaUpdateWrapper<Article>()
                .eq(Article::getId, articleId)
                .set(Article::getSummary, summary)
                .set(Article::getSummaryAi, 1));
    }
    // ==================================================================
    // 写作流程（阶段 1.5）
    // ==================================================================

    /**
     * {@inheritDoc}
     *
     * <p>临时实现：用户域与内容域同进程，直接更新快照并刷新 ES 文档；
     * user-service 独立后改为事件驱动（COMMENT 见切割方案 §12）。</p>
     */
    @Override
    @Transactional
    @CacheEvict(value = {"articleDetail", "hotArticles", "topAuthors"}, allEntries = true)
    public void refreshAuthorSnapshot(Long authorId, String authorName, String authorAvatar) {
        if (authorId == null) {
            return;
        }
        articleMapper.update(null, new LambdaUpdateWrapper<Article>()
                .eq(Article::getAuthorId, authorId)
                .set(Article::getAuthorName, authorName)
                .set(Article::getAuthorAvatar, authorAvatar));

        // 已发布文章的 ES 文档里也存了 authorName，不刷新会导致搜索结果里显示旧昵称
        List<Article> published = articleMapper.selectList(new LambdaQueryWrapper<Article>()
                .select(Article::getId)
                .eq(Article::getAuthorId, authorId)
                .eq(Article::getStatus, 1)
                .eq(Article::getDeleted, 0));
        for (Article article : published) {
            try {
                articleSearchService.indexById(article.getId());
            } catch (Exception e) {
                log.warn("刷新作者快照后重建 ES 文档失败，跳过: articleId={}, err={}",
                        article.getId(), e.getMessage());
            }
        }
    }

    @Override
    @Transactional
    public Long createDraft(Long authorId, String authorName, String authorAvatar, ArticleDraftParam param) {
        Article article = new Article();
        article.setAuthorId(authorId);
        article.setAuthorName(authorName);
        article.setAuthorAvatar(authorAvatar);
        article.setTitle(param.getTitle());
        article.setContent(param.getContent());
        article.setContentMarkdown(param.getContentMarkdown());
        article.setCover(param.getCover());
        article.setCategoryId(param.getCategoryId());
        article.setSummary(param.getSummary());
        article.setScheduledPublishTime(param.getScheduledPublishTime());
        // 强制草稿状态：客户端传什么 status 都不算
        article.setStatus(0);
        article.setDeleted(0);
        save(article);

        publishArticleSnapshot(article);

        syncArticleTags(article.getId(),
                param.getTagIds() != null ? param.getTagIds() : Collections.emptyList());
        return article.getId();
    }

    @Override
    @Transactional
    public void updateDraft(Long id, Long authorId, ArticleDraftParam param) {
        Article existing = requireOwnDraft(id, authorId);

        // 仅更新允许修改的非空字段
        if (param.getTitle() != null) existing.setTitle(param.getTitle());
        if (param.getContent() != null) existing.setContent(param.getContent());
        if (param.getCover() != null) existing.setCover(param.getCover());
        if (param.getCategoryId() != null) existing.setCategoryId(param.getCategoryId());
        if (param.getSummary() != null) existing.setSummary(param.getSummary());
        // contentMarkdown 允许设 null（从 Markdown 切到富文本时要清空）
        existing.setContentMarkdown(param.getContentMarkdown());
        // scheduledPublishTime 允许设 null（取消定时发布）
        existing.setScheduledPublishTime(param.getScheduledPublishTime());
        updateById(existing);

        publishArticleSnapshot(existing);

        // 前端传 null 表示不修改已有标签
        if (param.getTagIds() != null) {
            syncArticleTags(id, param.getTagIds());
        }

        articleVersionService.saveVersion(id, existing.getTitle(),
                existing.getContent(), existing.getContentMarkdown(), "手动保存");
    }

    @Override
    @Transactional
    public ArticlePublishResultDTO publishDraft(Long id, Long authorId,
                                                java.time.LocalDateTime scheduledPublishTime) {
        Article existing = getById(id);
        if (existing == null) {
            throw new BusinessException("草稿不存在");
        }
        if (!existing.getAuthorId().equals(authorId)) {
            throw new BusinessException("无权操作此文章");
        }
        if (existing.getStatus() != null && existing.getStatus() != 0) {
            throw new BusinessException("该文章已发布");
        }
        if (scheduledPublishTime != null) {
            existing.setScheduledPublishTime(scheduledPublishTime);
        }
        LocalDateTime scheduled = existing.getScheduledPublishTime();

        ArticlePublishResultDTO result = new ArticlePublishResultDTO();
        result.setId(id);
        result.setPlainText(toPlainText(existing.getContent()));

        // 定时发布：时间在未来 → 只保存定时时间，状态仍是草稿
        if (scheduled != null && scheduled.isAfter(LocalDateTime.now())) {
            updateById(existing);
            publishArticleSnapshot(existing);
            articleVersionService.saveVersion(id, existing.getTitle(),
                    existing.getContent(), existing.getContentMarkdown(), "设置定时发布");
            result.setStatus(existing.getStatus());
            result.setScheduled(true);
            return result;
        }

        // 立即发布
        existing.setStatus(1);
        existing.setPublishTime(scheduled != null ? scheduled : LocalDateTime.now());
        updateById(existing);
        publishArticleSnapshot(existing);
        articleVersionService.saveVersion(id, existing.getTitle(),
                existing.getContent(), existing.getContentMarkdown(), "发布");

        result.setStatus(existing.getStatus());
        result.setScheduled(false);
        result.setSummaryMissing(existing.getSummary() == null || existing.getSummary().isEmpty());
        return result;
    }

    @Override
    @Transactional
    public void offlineArticle(Long id, Long authorId) {
        Article existing = getById(id);
        if (existing == null) {
            throw new BusinessException("文章不存在");
        }
        if (!existing.getAuthorId().equals(authorId)) {
            throw new BusinessException("无权操作此文章");
        }
        if (existing.getStatus() == null || existing.getStatus() != 1) {
            throw new BusinessException("只能下架已发布状态的文章");
        }
        existing.setStatus(2);
        updateById(existing);
        publishArticleSnapshot(existing);
    }

    @Override
    @Transactional
    public void deleteOwnArticle(Long id, Long authorId) {
        Article existing = getById(id);
        if (existing == null) {
            throw new BusinessException("文章不存在");
        }
        if (!existing.getAuthorId().equals(authorId)) {
            throw new BusinessException("无权操作此文章");
        }
        // 先清理标签关联（触发标签计数更新），再逻辑删除文章
        cleanupArticleTags(id);
        removeById(id);
        publishArticleSnapshotDeleted(id);
    }

    @Override
    public PublicArticleVO getForEdit(Long id, Long userId) {
        Article article = getById(id);
        if (article == null) {
            throw new BusinessException("文章不存在");
        }
        if (!userId.equals(article.getAuthorId())) {
            throw new BusinessException("无权编辑此文章");
        }
        List<TagBriefDTO> tags = tagService
                .getTagsByArticleIds(Collections.singletonList(id))
                .getOrDefault(id, Collections.emptyList());

        PublicArticleVO vo = new PublicArticleVO();
        vo.setId(article.getId());
        vo.setTitle(article.getTitle());
        vo.setContent(article.getContent());
        vo.setContentMarkdown(article.getContentMarkdown());
        vo.setCover(article.getCover());
        vo.setSummary(article.getSummary());
        vo.setCategoryId(article.getCategoryId());
        vo.setAuthorId(article.getAuthorId());
        vo.setAuthorName(article.getAuthorName());
        vo.setCreateTime(article.getCreateTime());
        vo.setUpdateTime(article.getUpdateTime());
        vo.setTags(tags.stream().map(TagBriefDTO::getName).collect(Collectors.toList()));
        vo.setTagIds(tags.stream().map(TagBriefDTO::getId).collect(Collectors.toList()));
        return vo;
    }

    /**
     * 取出文章并校验"是作者本人且仍是草稿"
     *
     * @param id       文章ID
     * @param authorId 当前用户ID
     * @return 文章实体
     */
    private Article requireOwnDraft(Long id, Long authorId) {
        Article existing = getById(id);
        if (existing == null) {
            throw new BusinessException("草稿不存在");
        }
        if (!existing.getAuthorId().equals(authorId)) {
            throw new BusinessException("无权操作此文章");
        }
        if (existing.getStatus() != null && existing.getStatus() != 0) {
            throw new BusinessException("只能编辑草稿状态的文章");
        }
        return existing;
    }

    /**
     * HTML → 纯文本（供 RAG 向量化）
     *
     * @param html 正文 HTML
     * @return 纯文本，最多 5000 字
     */
    private String toPlainText(String html) {
        if (html == null) {
            return "";
        }
        String text = html.replaceAll("<[^>]+>", "").replaceAll("&nbsp;", " ");
        return text.length() > 5000 ? text.substring(0, 5000) : text;
    }
    // ==================================================================
    // 后台/定时任务用
    // ==================================================================

    @Override
    @Transactional
    public void createArticle(Article article) {
        save(article);
        publishArticleSnapshot(article);
    }

    @Override
    public Article getArticleForUpdate(Long id) {
        return getById(id);
    }

    @Override
    @Transactional
    public void saveArticle(Article article) {
        updateById(article);
        publishArticleSnapshot(article);
    }

    @Override
    @Transactional
    public void removeArticleWithTags(Long id) {
        cleanupArticleTags(id);
        removeById(id);
        publishArticleSnapshotDeleted(id);
    }

    @Override
    public int toggleUserTop(Long id, Long authorId) {
        Article article = getById(id);
        if (article == null || !authorId.equals(article.getAuthorId())) {
            throw new BusinessException("无权操作此文章");
        }
        int newTop = article.getUserTop() != null && article.getUserTop() == 1 ? 0 : 1;
        // 只更新 user_top 一列，避免整实体更新
        lambdaUpdate()
                .set(Article::getUserTop, newTop)
                .eq(Article::getId, id)
                .update();
        return newTop;
    }

    @Override
    public int publishDueScheduledArticles() {
        List<Article> due = list(new LambdaQueryWrapper<Article>()
                .eq(Article::getStatus, 0)
                .isNotNull(Article::getScheduledPublishTime)
                .le(Article::getScheduledPublishTime, LocalDateTime.now()));
        for (Article article : due) {
            article.setStatus(1);
            article.setPublishTime(article.getScheduledPublishTime());
            updateById(article);
            publishArticleSnapshot(article);
        }
        return due.size();
    }


    /**
     * {@inheritDoc}
     *
     * <p>Wrapper added in phase 1.5: the public method returns PageResult,
     * while the query still uses MyBatis-Plus IPage internally.</p>
     */
    @Override
    public PageResult<ArticleVO> pageArticles(ArticleQueryParam param) {
        IPage<ArticleVO> __p = pageArticlesRaw(param);
        return PageResult.of(__p.getRecords(), __p.getTotal(),
                __p.getCurrent(), __p.getSize());
    }

    /**
     * {@inheritDoc}
     *
     * <p>Wrapper added in phase 1.5: the public method returns PageResult,
     * while the query still uses MyBatis-Plus IPage internally.</p>
     */
    @Override
    public PageResult<ArticleVO> pageMy_Articles(My_ArticleQueryParam param) {
        IPage<ArticleVO> __p = pageMy_ArticlesRaw(param);
        return PageResult.of(__p.getRecords(), __p.getTotal(),
                __p.getCurrent(), __p.getSize());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<PublicArticleVO> pagePublicArticles(PublicArticleQueryParam param) {
        return pagePublicArticles(param, null);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<PublicArticleVO> pagePublicArticles(PublicArticleQueryParam param, List<Long> authorIds) {
        IPage<PublicArticleVO> __p = pagePublicArticlesRaw(param, authorIds);
        return PageResult.of(__p.getRecords(), __p.getTotal(),
                __p.getCurrent(), __p.getSize());
    }

    /**
     * {@inheritDoc}
     *
     * <p>Wrapper added in phase 1.5: the public method returns PageResult,
     * while the query still uses MyBatis-Plus IPage internally.</p>
     */
    @Override
    public PageResult<PublicArticleVO> pageByTag(int pageNum, int pageSize, Long tagId) {
        IPage<PublicArticleVO> __p = pageByTagRaw(pageNum, pageSize, tagId);
        return PageResult.of(__p.getRecords(), __p.getTotal(),
                __p.getCurrent(), __p.getSize());
    }

    /**
     * {@inheritDoc}
     *
     * <p>Wrapper added in phase 1.5: the public method returns PageResult,
     * while the query still uses MyBatis-Plus IPage internally.</p>
     */
    @Override
    public PageResult<PublicArticleVO> pageDraftsByAuthor(int pageNum, int pageSize, Long authorId) {
        IPage<PublicArticleVO> __p = pageDraftsByAuthorRaw(pageNum, pageSize, authorId);
        return PageResult.of(__p.getRecords(), __p.getTotal(),
                __p.getCurrent(), __p.getSize());
    }

    /**
     * {@inheritDoc}
     *
     * <p>Wrapper added in phase 1.5: the public method returns PageResult,
     * while the query still uses MyBatis-Plus IPage internally.</p>
     */
    @Override
    public PageResult<PublicArticleVO> pagePublicByAuthor(int pageNum, int pageSize, Long authorId) {
        IPage<PublicArticleVO> __p = pagePublicByAuthorRaw(pageNum, pageSize, authorId);
        return PageResult.of(__p.getRecords(), __p.getTotal(),
                __p.getCurrent(), __p.getSize());
    }

    /**
     * {@inheritDoc}
     *
     * <p>Wrapper added in phase 1.5: the public method returns PageResult,
     * while the query still uses MyBatis-Plus IPage internally.</p>
     */
    @Override
    public PageResult<PublicArticleVO> pageFavorites(int pageNum, int pageSize, Long userId) {
        IPage<PublicArticleVO> __p = pageFavoritesRaw(pageNum, pageSize, userId);
        return PageResult.of(__p.getRecords(), __p.getTotal(),
                __p.getCurrent(), __p.getSize());
    }
    // ==================================================================
    // A2（2026-11-16）：文章快照事件（交互域读模型 cms_article_snapshot 的数据源）
    //
    // 为什么在这些方法里发：文章标题/作者/状态只在内容域变化，
    // 交互域不能读 cms_article，所以所有写路径都要在同一事务内写 outbox。
    // ==================================================================

    /**
     * 发布文章快照变更事件（UPSERT）
     *
     * @param article 文章实体（需有 id/title/authorId/status）
     */
    private void publishArticleSnapshot(Article article) {
        if (article == null || article.getId() == null) {
            return;
        }
        ArticleSnapshotChangedEvent event = new ArticleSnapshotChangedEvent(
                article.getId(), article.getTitle(), article.getAuthorId(),
                article.getStatus(), false, System.currentTimeMillis());
        eventPublisher.publish("ARTICLE_SNAPSHOT_CHANGED",
                ContentMqConstants.ARTICLE_SNAPSHOT_EXCHANGE,
                ContentMqConstants.ARTICLE_SNAPSHOT_ROUTING_KEY, event);
    }

    /**
     * 发布文章快照删除事件（逻辑删除文章时）
     *
     * @param articleId 文章ID
     */
    private void publishArticleSnapshotDeleted(Long articleId) {
        if (articleId == null) {
            return;
        }
        ArticleSnapshotChangedEvent event = new ArticleSnapshotChangedEvent(
                articleId, null, null, null, true, System.currentTimeMillis());
        eventPublisher.publish("ARTICLE_SNAPSHOT_CHANGED",
                ContentMqConstants.ARTICLE_SNAPSHOT_EXCHANGE,
                ContentMqConstants.ARTICLE_SNAPSHOT_ROUTING_KEY, event);
    }

    /**
     * 获取文章点赞和收藏状态
     *
     * @param userId    用户ID
     * @param articleId 文章ID
     * @return 文章点赞和收藏状态
     */
    @Override
    public ArticlefavoritesAndlikeStatusVO getFavoritesAndLikeStatus(Long userId, Long articleId) {
        return articleMapper.selectArticlefavoritesAndlikeStatus(userId, articleId);
    }
}
