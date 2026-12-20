package org.example.cmscontent.modules.article.service;

import org.example.cmsadmin.common.result.PageResult;
import org.example.cmscontent.modules.article.dto.ArticleCardDTO;
import org.example.cmscontent.modules.article.dto.ArticleContentDTO;
import org.example.cmscontent.modules.article.dto.ArticleBriefDTO;
import org.example.cmscontent.modules.article.dto.ArticleDraftParam;
import org.example.cmscontent.modules.article.dto.ArticlePublishResultDTO;
import org.example.cmscontent.modules.article.dto.ArticleQueryParam;
import org.example.cmscontent.modules.article.dto.ArticleSitemapDTO;
import org.example.cmscontent.modules.article.dto.ArticleStatRowDTO;
import org.example.cmscontent.modules.article.dto.ArticleStatsDTO;
import org.example.cmscontent.modules.article.dto.DashboardContentStatsDTO;
import org.example.cmscontent.modules.article.dto.EditorArticleStatsDTO;
import org.example.cmscontent.modules.article.dto.ArticleStatsQuery;
import org.example.cmscontent.modules.article.dto.ArticleSummaryContextDTO;
import org.example.cmscontent.modules.article.dto.My_ArticleQueryParam;
import org.example.cmscontent.modules.article.entity.Article;
import org.example.cmscontent.modules.article.vo.ArticleVO;
import org.example.cmscontent.modules.article.dto.PublicArticleQueryParam;
import org.example.cmscontent.modules.article.vo.ArticlefavoritesAndlikeStatusVO;
import org.example.cmscontent.modules.article.vo.PublicArticleVO;
import org.example.cmscontent.modules.article.vo.TopAuthorVO;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface ArticleService {
    /**
     * 分页分页查询文章
     *
     * @param param 查询参数
     * @return 文章分页结果
     */
    PageResult<ArticleVO> pageArticles(ArticleQueryParam param);

    /**
     * 根据id查询文章
     *
     * @param id 文章id
     * @return 文章
     */
    ArticleVO getArticle(Long id);

    /**
     * 分页查询当前用户发布的文章
     *
     * @param param 查询参数
     * @return 文章分页结果
     */
    PageResult<ArticleVO> pageMy_Articles(My_ArticleQueryParam param);

    void likeArticle(Long articleId);

    // ==================== 用户端公开 API ====================

    /**
     * 用户端分页查询已发布文章
     * <p>
     * 只返回 status=1（已发布）的文章，支持关键词和分类筛选
     * </p>
     *
     * @param param 用户端查询参数
     * @return 公开文章分页结果
     */
    PageResult<PublicArticleVO> pagePublicArticles(PublicArticleQueryParam param);

    /**
     * 用户端分页查询已发布文章（可按作者集合过滤）
     *
     * <h3>内容域边界（重要）</h3>
     * <p>
     * 本方法只认两样东西：<b>查询参数</b>（关键词/分类/排序）和 <b>作者ID集合</b>。
     * 它<b>不知道"关注"是什么</b> —— "关注 Tab" 由 API/BFF 层翻译成
     * {@code authorIds} + {@code orderBy=latest} 后再调用本方法。
     * 这样内容域搬迁到 content-service 后接口与语义原样可用，不需要访问交互域的数据。
     * </p>
     *
     * @param param     用户端查询参数（orderBy 只接受 recommend/latest/hot）
     * @param authorIds 作者ID过滤集合；null 或空表示不按作者过滤
     * @return 公开文章分页结果
     */
    PageResult<PublicArticleVO> pagePublicArticles(PublicArticleQueryParam param, List<Long> authorIds);

    /**
     * 用户端查询文章详情（含作者头像）
     * <p>
     * 纯读缓存接口，不负责阅读量自增；阅读量/阅读历史由 {@link #recordPublicView(Long, String, String)} 旁路完成。
     * </p>
     *
     * @param id 文章ID
     * @return 公开文章详情
     */
    PublicArticleVO getPublicArticle(Long id);

    /**
     * 记录一次公开文章阅读（自增阅读量 + 写阅读历史事件）
     * <p>
     * 由 BFF 在读取详情缓存之后调用；文章不存在或未发布时返回 null，不抛异常。
     * </p>
     *
     * @param id    文章ID
     * @param title 文章标题快照（阅读历史用）
     * @param cover 文章封面快照（阅读历史用）
     * @return 自增后的阅读量；文章不存在/未发布时为 null
     */
    Integer recordPublicView(Long id, String title, String cover);

    /**
     * 查询热门文章 Top10（按阅读量降序）
     *
     * @return 热门文章列表
     */
    List<PublicArticleVO> getHotArticles();

    /**
     * 查询活跃作者 Top10（按已发布文章数降序）
     *
     * @return 活跃作者列表
     */
    List<TopAuthorVO> getTopAuthors();

    /**
     * 收藏/取消收藏文章（toggle 模式）
     * <p>
     * 用户未收藏时执行收藏（favorites+1），已收藏时执行取消（favorites-1）
     * </p>
     *
     * @param articleId 文章ID
     * @return true-已收藏 false-已取消
     */
    boolean favoriteArticle(Long articleId);

    /**
     * 批量加载文章的内容标签
     * <p>
     * 根据传入 VO 列表中的文章 ID 批量查询 cms_article_tag + cms_tag，
     * 将标签名称列表写入每个 VO 的 tags 和 tagIds 字段。
     * 用于列表查询后统一填充标签信息，避免 N+1 查询。
     * </p>
     *
     * @param vos 文章 VO 列表（原地修改）
     */
    void enrichTags(List<PublicArticleVO> vos);

    /**
     * 清理文章的所有标签关联并更新标签计数
     * <p>
     * 删除文章前调用，清除 cms_article_tag 中的关联记录，
     * 并同步更新 cms_tag 的 article_count。
     * </p>
     *
     * @param articleId 文章ID
     */
    void cleanupArticleTags(Long articleId);

    /**
     * 同步文章标签关联（全量替换模式，带事务）
     * <p>
     * 先删后插：删除该文章所有旧关联，批量插入新关联，
     * 最后批量更新受影响标签的 article_count。
     * tagIds 为空时仅清除不插入（等价于 cleanupArticleTags）。
     * </p>
     *
     * @param articleId 文章ID
     * @param tagIds    标签ID列表（非 null，空列表表示清空）
     */
    void syncArticleTags(Long articleId, List<Long> tagIds);

    // ==================================================================
    // 以下是「供其他模块调用」的接口（阶段 1.2 / 1.3 新增）
    //
    // 背景：分类、评论、系列、公告这几个模块以前直接 import ArticleMapper /
    // UserMapper 查别人的表。改成走 Service 接口后，好处是：
    //   ① 文章/用户模块可以自己决定怎么实现（加缓存、改表结构、换数据源）
    //   ② 阶段 3 拆服务时，只需把这里的实现换成 Feign 调用，调用方代码不用动
    //   ③ 业务规则（校验、事务、事件）不会再被绕过
    //
    // 这些方法都刻意设计得"窄"：只暴露跨模块真正需要的字段和信息量。
    // ==================================================================

    /**
     * 判断某个分类下是否还有文章（分类删除前的占用校验）
     *
     * <p>对应原来 {@code CategoryServiceImpl} 里直接调 {@code articleMapper.countByCategoryId}。
     * 这里只回答"有还是没有"，不返回数量 —— 调用方只用于抛异常，多给信息没有意义。</p>
     *
     * @param categoryId 分类ID
     * @return true=该分类下还有文章（不可删除）
     */
    boolean hasArticlesInCategory(Long categoryId);

    /**
     * 查询文章精简信息（跨模块专用，含 id / 标题 / 作者ID / 状态）
     *
     * <p>取代评论模块、系列模块直接调 {@code articleMapper.selectById}。
     * 只返回这 4 个字段，不返回正文、不 JOIN 分类作者，避免为了"取个标题"
     * 拉出一整篇文章。</p>
     *
     * <p>返回 {@code null} 表示文章不存在（含已逻辑删除）——
     * 调用方据此抛"文章不存在"，与原来的判空语义一致。</p>
     *
     * @param articleId 文章ID
     * @return 精简信息，不存在时返回 null
     */
    ArticleBriefDTO getArticleBrief(Long articleId);

    /**
     * 批量查询文章精简信息（**跨模块循环场景必须用这个，不要循环调上面的单个方法**）
     *
     * <h4>为什么必须有批量版</h4>
     * <p>
     * 同进程时循环调 {@code getArticleBrief} 只是 N 次本地方法调用，代价可以忽略；
     * 但阶段 3/4 拆成独立服务后，每次调用就是一次 HTTP 往返 ——
     * 一个 20 篇文章的系列页会变成 20 次网络请求，总耗时从 1ms 涨到 200ms+，
     * 而且任何一个超时都要单独处理。
     * </p>
     * <p>
     * 所以约定：<b>凡是在循环里取文章信息的地方，一律用这个方法。</b>
     * </p>
     *
     * @param articleIds 文章ID集合，允许为空
     * @return 文章ID → 精简信息；入参为空时返回空 Map（不返回 null）；
     *         不存在（含已逻辑删除）的 ID 不会出现在 Map 里
     */
    Map<Long, ArticleBriefDTO> getArticleBriefs(Collection<Long> articleIds);

    /**
     * 批量查询文章标题（供列表类 VO 填充冗余标题字段，避免 N+1）
     *
     * @param articleIds 文章ID集合，允许为空
     * @return 文章ID → 标题的映射；入参为空时返回空 Map（不返回 null）
     */
    Map<Long, String> getArticleTitles(Collection<Long> articleIds);


    // ==================================================================
    // 以下是「供 AI 助手（CmsTools）等统计场景调用」的接口（阶段 1.4 新增）
    //
    // 背景：CmsTools 的 11 个 @Tool 方法以前是这么写的：
    //   articleService.list(new LambdaQueryWrapper<Article>()
    //           .eq(Article::getStatus, 1).orderByDesc(Article::getViews).last("LIMIT 5"))
    // 既 import 了 Article 实体、又知道表字段名、还自己拼 SQL 片段（LIMIT）。
    // 拆服务后这部分代码一行都用不了（LambdaQueryWrapper 传不过 HTTP）。
    //
    // 现在改成三个"业务语义"方法：要统计、要统计行、要我写过哪些文章的ID。
    // ==================================================================

    /**
     * 文章计数统计（总数 / 已发布 / 草稿）
     *
     * @param authorId 作者ID；传 {@code null} 表示统计全站
     * @return 三个计数的 DTO（不含"未发布"，它由调用方用 total-published 得出）
     */
    ArticleStatsDTO getArticleStats(Long authorId);

    /**
     * 按条件查询文章「统计行」（供分类分布、标签统计、评论排行等聚合场景）
     *
     * <p>条件用 {@link ArticleStatsQuery} 表达，不暴露 SQL/实体；
     * 返回的每一行只含统计需要的计量字段，不含正文。</p>
     *
     * <p>故意不做分页：调用方都是"取前 N 条做统计"，条件里带 {@code limit} 即可
     * （上限 {@link ArticleStatsQuery#MAX_LIMIT}，防止一次拉全表）。</p>
     *
     * @param query 查询条件（非 null）
     * @return 统计行列表；没有匹配时返回空列表（不返回 null）
     */
    List<ArticleStatRowDTO> queryArticleStats(ArticleStatsQuery query);

    /**
     * 查询某作者写过的所有文章ID（不含逻辑删除）
     *
     * <p>用于"我的标签统计""我文章收到的最新评论"这类需要先圈定文章范围的场景。
     * 只返回 ID，不返回实体 —— 调用方拿到 ID 后再去问对应模块要数据。</p>
     *
     * @param authorId 作者ID
     * @return 文章ID列表；没有时返回空列表（不返回 null）
     */
    List<Long> getArticleIdsByAuthor(Long authorId);
    /**
     * 仪表盘内容统计（一次拿全，避免拆服务后多次远程调用）
     *
     * @param authorId 作者ID；{@code null} 表示全站
     * @return 文章总数 + 近7天新建趋势 + 该作者文章ID（authorId 为 null 时为空）
     */
    DashboardContentStatsDTO getDashboardContentStats(Long authorId);

    /**
     * 编辑视角的文章统计（统计页用）
     *
     * @param authorId 作者ID
     * @return 文章数/本月数/总阅读/7日趋势/分类分布/Top10
     */
    EditorArticleStatsDTO getEditorArticleStats(Long authorId);

    /**
     * 取文章内容快照（供 AI 审核、RAG 索引、版本回滚）
     *
     * <p>
     * 阶段 1.4：{@code AiAuditServiceImpl.auditArticle} 以前用
     * {@code articleService.getById(id)} 拿整个 {@code Article} 实体，
     * 只用其中的 {@code content}。现在只给"内容相关的那几个字段"。
     * </p>
     *
     * @param articleId 文章ID
     * @return id/title/content/contentMarkdown；文章不存在或已删除时返回 null
     */
    ArticleContentDTO getArticleContent(Long articleId);

    /**
     * 写入 AI 风险等级（审核结果）
     *
     * <p>取代 AI 模块自己拼 {@code LambdaUpdateWrapper<Article>} 写 {@code ai_risk}。</p>
     *
     * @param articleId 文章ID
     * @param aiRisk    风险等级文本（如 LOW / MEDIUM / HIGH）
     */
    void updateAiRisk(Long articleId, String aiRisk);

    // ==================================================================
    // 以下是「供 BFF（modules/api）调用」的接口（阶段 1.10 新增）
    //
    // api 模块是给前端拼数据的层，原本有 11 处直接调别人的 Mapper
    // （article/comment/follow/tag/user 五个域）。
    // 这里补齐它需要的能力，让它只依赖 Service。
    // ==================================================================

    /**
     * 列出需要重建 RAG 索引的文章（已发布 + 正文非空）
     *
     * <p>
     * 只返回 id + content —— 重建索引只需要这两样。
     * 改造前 {@code PublicAiController} 拉的是整行 Article（含审计字段）。
     * </p>
     *
     * @return 文章内容快照列表；没有时返回空列表（不返回 null）
     */
    List<ArticleContentDTO> listIndexableArticles();

    /**
     * 列出 sitemap 需要的条目（已发布文章，按发布时间倒序）
     *
     * @return id + publishTime 列表；没有时返回空列表（不返回 null）
     */
    List<ArticleSitemapDTO> listSitemapEntries();

    /**
     * 批量查询文章卡片（供"相关推荐"这类轻量展示）
     *
     * <p>
     * 取代 {@code PublicAiRecommendController} 直接 {@code selectBatchIds} 后
     * 把整个 {@code Article} 实体返回给前端的做法 —— 那会把 auditorId/deleted/aiRisk
     * 等内部字段也序列化出去。
     * </p>
     *
     * @param articleIds 文章ID集合，允许为空
     * @return 卡片列表（顺序不保证，前端按需排序）；入参为空时返回空列表
     */
    List<ArticleCardDTO> getRecommendCards(Collection<Long> articleIds);

    /**
     * 按标签分页查询已发布文章（公开接口用）
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param tagId    标签ID
     * @return 分页结果
     */
    PageResult<PublicArticleVO> pageByTag(int pageNum, int pageSize, Long tagId);

    /**
     * 把文章内容恢复成指定版本（版本回滚用）
     *
     * <p>
     * 取代控制器里拼 {@code LambdaUpdateWrapper} 直接写三列的做法。
     * 注意这里刻意用 update 而不是 save：
     * 需要"即使字段值为空也写进去"，避免 MyBatis-Plus 的 null 字段跳过策略。
     * </p>
     *
     * @param articleId       文章ID
     * @param title           标题
     * @param content         正文
     * @param contentMarkdown Markdown 原文
     */
    void restoreVersionContent(Long articleId, String title, String content, String contentMarkdown);
    /**
     * 分页查询某作者的草稿（含所有非发布状态，仅作者本人可看）
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param authorId 作者ID
     * @return 分页结果
     */
    PageResult<PublicArticleVO> pageDraftsByAuthor(int pageNum, int pageSize, Long authorId);

    /**
     * 分页查询某作者的已发布文章（公开）
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param authorId 作者ID
     * @return 分页结果
     */
    PageResult<PublicArticleVO> pagePublicByAuthor(int pageNum, int pageSize, Long authorId);

    /**
     * 分页查询某用户收藏的文章
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param userId   用户ID
     * @return 分页结果
     */
    PageResult<PublicArticleVO> pageFavorites(int pageNum, int pageSize, Long userId);
    /**
     * 取文章摘要生成所需的上下文（供 AI 摘要模块）
     *
     * <p>
     * 阶段 1.5：取代 AI 模块用 {@code getById(articleId)} 拿整个 {@code Article} 实体的做法。
     * 只给 {@code id / content / summary / summaryAi} 四个字段 —— 摘要生成只需要这些。
     * </p>
     *
     * @param articleId 文章ID
     * @return 摘要上下文；文章不存在时返回 null
     */
    ArticleSummaryContextDTO getSummaryContext(Long articleId);

    /**
     * 写入 AI 生成的摘要，并把 {@code summary_ai} 标记为 1
     *
     * <p>取代 AI 模块自己拼 {@code LambdaUpdateWrapper<Article>} 直接写两列。</p>
     *
     * @param articleId 文章ID
     * @param summary   AI 生成的摘要
     */
    void updateAiSummary(Long articleId, String summary);
    // ==================================================================
    // 写作流程（阶段 1.5）
    //
    // 改前这些逻辑全在 BFF 里，且都围绕 Article 实体做 read-modify-write：
    //   createDraft/publishDraft/offlineArticle/deleteArticle/editArticle
    // 改后：入参出参都是 DTO，实体只在文章模块内部流转。
    // 每个方法内部都做"是否作者"校验，BFF 不再自己判。
    // ==================================================================

    /**
     * 创建草稿
     *
     * @param authorId   作者ID（由控制器从登录态取）
     * @param authorName 作者昵称（用于列表展示，避免每次 join 用户表）
     * @param param      草稿内容
     * @return 新文章ID
     */
    Long createDraft(Long authorId, String authorName, String authorAvatar, ArticleDraftParam param);

    /**
     * 刷新某作者在所有文章上的"作者昵称/头像快照"（用户资料变更后调用）
     *
     * <p>⚠️ 临时实现：用户域与内容域同进程，直接调用；user-service 独立后改为
     * "用户资料变更事件 → 内容域消费刷新"（切割方案 §12.2）。</p>
     *
     * @param authorId     作者ID（= 用户ID）
     * @param authorName   最新昵称（空则由调用方回退用户名）
     * @param authorAvatar 最新头像
     */
    void refreshAuthorSnapshot(Long authorId, String authorName, String authorAvatar);

    /**
     * 更新草稿（仅作者、仅 status=0）
     *
     * <p>只更新传入的非空字段；{@code contentMarkdown} 与
     * {@code scheduledPublishTime} 例外 —— 允许显式置空。</p>
     *
     * @param id       文章ID
     * @param authorId 当前用户ID
     * @param param    更新内容
     */
    void updateDraft(Long id, Long authorId, ArticleDraftParam param);

    /**
     * 发布草稿（或设置定时发布）
     *
     * @param id                    文章ID
     * @param authorId              当前用户ID
     * @param scheduledPublishTime  定时发布时间（null = 立即发布）
     * @return 发布结果（含 BFF 编排所需的事实）
     */
    ArticlePublishResultDTO publishDraft(Long id, Long authorId, java.time.LocalDateTime scheduledPublishTime);

    /**
     * 下架文章（status 1 → 2，仅作者）
     *
     * @param id       文章ID
     * @param authorId 当前用户ID
     */
    void offlineArticle(Long id, Long authorId);

    /**
     * 删除自己的文章（逻辑删除 + 清理标签关联，仅作者）
     *
     * @param id       文章ID
     * @param authorId 当前用户ID
     */
    void deleteOwnArticle(Long id, Long authorId);

    /**
     * 编辑页数据（含 contentMarkdown 与已选标签，仅作者可见）
     *
     * @param id     文章ID
     * @param userId 当前用户ID
     * @return 编辑页所需的文章视图
     */
    org.example.cmscontent.modules.article.vo.PublicArticleVO getForEdit(Long id, Long userId);
    // ==================================================================
    // 后台/定时任务用（阶段 1.5 摘 IService 时补）
    //
    // 这些方法只在文章模块内部（My_ArticleController / ScheduledPublishTask）
    // 和 AI 工具（CmsTools 计数）使用，因此参数/返回值允许是实体 ——
    // 跨模块调用一律走上面那些 DTO 方法。
    // ==================================================================

    /**
     * 后台发表文章（作者信息由调用方填好）
     *
     * @param article 文章
     */
    void createArticle(Article article);

    /**
     * 按ID取文章（后台编辑/删除前的校验用）
     *
     * @param id 文章ID
     * @return 文章；不存在返回 null
     */
    Article getArticleForUpdate(Long id);

    /**
     * 保存文章修改（后台编辑、个人置顶切换）
     *
     * @param article 文章
     */
    void saveArticle(Article article);

    /**
     * 逻辑删除文章并清理标签关联
     *
     * @param id 文章ID
     */
    void removeArticleWithTags(Long id);

    /**
     * 切换个人置顶（只更新 user_top 一列）
     *
     * @param id       文章ID
     * @param authorId 当前用户ID
     * @return 切换后的值；文章不存在或非本人时抛 BusinessException
     */
    int toggleUserTop(Long id, Long authorId);

    /**
     * 把到期的定时文章从草稿改为已发布（每 30 秒由定时任务调用）
     *
     * <p>只更新 status 和 publish_time，不触发 AI 摘要/审核。</p>
     *
     * @return 本次发布的条数
     */
    int publishDueScheduledArticles();

    /**
     * 获取文章收藏和点赞状态
     *
     * @param userId    用户ID
     * @param articleId 文章ID
     * @return 收藏和点赞状态
     */
    ArticlefavoritesAndlikeStatusVO getFavoritesAndLikeStatus(Long userId, Long articleId);
}
