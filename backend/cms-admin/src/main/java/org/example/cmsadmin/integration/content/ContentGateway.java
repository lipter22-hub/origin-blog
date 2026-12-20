package org.example.cmsadmin.integration.content;

import feign.FeignException;
import feign.RetryableException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.exception.RemoteServiceException;
import org.example.cmsadmin.common.resilience.ResilienceExecutor;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.modules.article.dto.ArticleBriefDTO;
import java.time.LocalDateTime;
import org.example.cmsadmin.modules.article.vo.ArticlefavoritesAndlikeStatusVO;
import org.example.cmsadmin.modules.series.dto.SeriesCreateParam;
import org.example.cmsadmin.modules.article.dto.ArticlePublishResultDTO;
import org.example.cmsadmin.modules.article.dto.ArticleDraftParam;
import org.example.cmsadmin.modules.article.dto.ArticleCardDTO;
import org.example.cmsadmin.modules.article.dto.ArticleContentDTO;
import org.example.cmsadmin.modules.article.dto.ArticleSitemapDTO;
import org.example.cmsadmin.modules.article.dto.ArticleStatRowDTO;
import org.example.cmsadmin.modules.article.dto.ArticleStatsDTO;
import org.example.cmsadmin.modules.article.dto.ArticleStatsQuery;
import org.example.cmsadmin.modules.article.dto.ArticleSummaryContextDTO;
import org.example.cmsadmin.modules.article.dto.DashboardContentStatsDTO;
import org.example.cmsadmin.modules.article.dto.EditorArticleStatsDTO;
import org.example.cmsadmin.modules.article.dto.PublicArticleQueryParam;
import org.example.cmsadmin.modules.article.vo.ArticleVersionVO;
import org.example.cmsadmin.modules.article.vo.PublicArticleVO;
import org.example.cmsadmin.modules.article.vo.TopAuthorVO;
import org.example.cmsadmin.modules.category.vo.CategoryVO;
import org.example.cmsadmin.modules.series.dto.SeriesBriefDTO;
import org.example.cmsadmin.modules.series.vo.SeriesVO;
import org.example.cmsadmin.modules.tag.dto.TagUsageDTO;
import org.example.cmsadmin.modules.tag.vo.TagVO;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 内容域调用适配层（3F-2）
 *
 * <h3>为什么要这一层</h3>
 * <ol>
 *   <li><b>错误语义转换</b>：内容域业务异常是 HTTP 200 + code≠200（与主站一致），
 *       Feign 不会自动抛异常；不检查 code 会把"用户未登录/文章不存在"当成成功。</li>
 *   <li><b>网络异常转换</b>：超时/连接失败抛 FeignException，转成 BusinessException 的友好文案，
 *       避免暴露 500 堆栈。</li>
 *   <li><b>调用点收敛</b>：BFF 只依赖本类，不直接依赖 Feign 接口；3G 后删除主站副本时改动面最小。</li>
 * </ol>
 *
 * <p>3F-3 起逐步把主站 BFF 的本地 Service 调用替换为这里的方法；本步先接"热门文章"做冒烟。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ContentGateway {

    private final ContentArticleClient articleClient;
    private final ContentSeriesClient seriesClient;
    private final ContentTagCategoryClient tagCategoryClient;
    private final ContentEsClient esClient;

    /** 内容域读接口熔断（阶段 5.2；阈值/开关见 cms.resilience.content-read） */
    private final ResilienceExecutor resilience;

    // ==================== 文章读 ====================

    /**
     * 公开文章分页
     *
     * @param param     查询参数
     * @param authorIds 作者ID集合（可空；关注 Tab 用）
     * @return 分页
     */
    public PageResult<PublicArticleVO> pagePublicArticles(PublicArticleQueryParam param, List<Long> authorIds) {
        return resilience.executeContentRead(
                () -> {
                    if (authorIds == null || authorIds.isEmpty()) {
                        return call(() -> articleClient.pagePublicArticles(null, param));
                    }
                    return call(() -> articleClient.pagePublicArticles(authorIds, param));
                },
                () -> PageResult.empty(
                        param.getPageNum() == null ? 1 : param.getPageNum(),
                        param.getPageSize() == null ? 10 : param.getPageSize()));
    }

    /**
     * 公开文章详情
     *
     * @param id 文章ID
     * @return 详情
     */
    public PublicArticleVO getPublicArticle(Long id) {
        return resilience.executeContentRead(
                () -> call(() -> articleClient.getPublicArticle(id)),
                () -> {
                    throw new RemoteServiceException("文章服务暂时不可用，请稍后重试");
                });
    }

    /**
     * 记录一次公开文章阅读（旁路，不参与详情熔断/降级）
     * <p>
     * 阅读量计数与阅读历史是详情主流程的旁路：失败只记录警告并返回 null，
     * 不能让“计数失败”把已经取到的文章详情变成 503。
     * </p>
     *
     * @param id    文章ID
     * @param title 文章标题快照
     * @param cover 文章封面快照
     * @return 自增后的阅读量；调用失败或文章已下架时为 null
     */
    public Integer recordPublicView(Long id, String title, String cover) {
        try {
            return call(() -> articleClient.recordPublicView(id, title, cover));
        } catch (Exception e) {
            log.warn("记录文章阅读失败: articleId={}, msg={}", id, e.getMessage());
            return null;
        }
    }

    /**
     * 热门文章
     *
     * @return 热门文章
     */
    public List<PublicArticleVO> getHotArticles() {
        return resilience.executeContentRead(
                () -> call(articleClient::getHotArticles),
                () -> Collections.<PublicArticleVO>emptyList());
    }

    /**
     * Top 作者
     *
     * @return Top 作者
     */
    public List<TopAuthorVO> getTopAuthors() {
        return resilience.executeContentRead(
                () -> call(articleClient::getTopAuthors),
                () -> Collections.<TopAuthorVO>emptyList());
    }

    /**
     * 单篇精简信息
     *
     * @param id 文章ID
     * @return 精简信息
     */
    public ArticleBriefDTO getArticleBrief(Long id) {
        return call(() -> articleClient.getArticleBrief(id));
    }

    /**
     * 批量精简信息
     *
     * @param ids 文章ID集合
     * @return id → 精简信息
     */
    public Map<Long, ArticleBriefDTO> getArticleBriefs(Collection<Long> ids) {
        return call(() -> articleClient.getArticleBriefs(ids));
    }

    /**
     * 批量标题
     *
     * @param ids 文章ID集合
     * @return id → 标题
     */
    public Map<Long, String> getArticleTitles(Collection<Long> ids) {
        return call(() -> articleClient.getArticleTitles(ids));
    }

    /**
     * 文章正文
     *
     * @param id 文章ID
     * @return 正文
     */
    public ArticleContentDTO getArticleContent(Long id) {
        return call(() -> articleClient.getArticleContent(id));
    }

    /**
     * 可索引文章
     *
     * @return 可索引文章
     */
    public List<ArticleContentDTO> listIndexableArticles() {
        return call(articleClient::listIndexableArticles);
    }

    /**
     * 站点地图
     *
     * @return sitemap 条目
     */
    public List<ArticleSitemapDTO> listSitemapEntries() {
        return call(articleClient::listSitemapEntries);
    }

    /**
     * 推荐卡片
     *
     * @param ids 候选文章ID
     * @return 推荐卡片
     */
    public List<ArticleCardDTO> getRecommendCards(Collection<Long> ids) {
        return call(() -> articleClient.getRecommendCards(ids));
    }

    /**
     * 按标签分页
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param tagId    标签ID
     * @return 分页
     */
    public PageResult<PublicArticleVO> pageByTag(int pageNum, int pageSize, Long tagId) {
        return resilience.executeContentRead(
                () -> call(() -> articleClient.pageByTag(pageNum, pageSize, tagId)),
                () -> PageResult.empty(pageNum, pageSize));
    }

    /**
     * 按作者分页
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param authorId 作者ID
     * @return 分页
     */
    public PageResult<PublicArticleVO> pagePublicByAuthor(int pageNum, int pageSize, Long authorId) {
        return resilience.executeContentRead(
                () -> call(() -> articleClient.pagePublicByAuthor(pageNum, pageSize, authorId)),
                () -> PageResult.empty(pageNum, pageSize));
    }

    /**
     * 我的草稿
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param authorId 作者ID
     * @return 分页
     */
    public PageResult<PublicArticleVO> pageDraftsByAuthor(int pageNum, int pageSize, Long authorId) {
        return call(() -> articleClient.pageDraftsByAuthor(pageNum, pageSize, authorId));
    }

    /**
     * 我的收藏
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param userId   用户ID
     * @return 分页
     */
    public PageResult<PublicArticleVO> pageFavorites(int pageNum, int pageSize, Long userId) {
        return call(() -> articleClient.pageFavorites(pageNum, pageSize, userId));
    }

    public ArticlefavoritesAndlikeStatusVO getArticlefavoritesAndlikeStatus(Long userId, Long articleId) {
        return call(() -> articleClient.getArticlefavoritesAndlikeStatus(userId, articleId));
    }

    /**
     * 编辑回显
     *
     * @param id     文章ID
     * @param userId 当前用户ID
     * @return 编辑回显
     */
    public PublicArticleVO getForEdit(Long id, Long userId) {
        return call(() -> articleClient.getForEdit(id, userId));
    }

    /**
     * AI 摘要上下文
     *
     * @param id 文章ID
     * @return 摘要上下文
     */
    public ArticleSummaryContextDTO getSummaryContext(Long id) {
        return call(() -> articleClient.getSummaryContext(id));
    }

    /**
     * 批量补标签（返回补好的列表；调用方必须替换原列表）
     *
     * @param vos 文章列表
     * @return 补标签后的列表
     */
    public List<PublicArticleVO> enrichTags(List<PublicArticleVO> vos) {
        return call(() -> articleClient.enrichTags(vos));
    }

    /**
     * 作者文章统计
     *
     * @param authorId 作者ID
     * @return 统计
     */
    public ArticleStatsDTO getArticleStats(Long authorId) {
        return call(() -> articleClient.getArticleStats(authorId));
    }

    /**
     * 多条件统计
     *
     * @param query 查询条件
     * @return 统计行
     */
    public List<ArticleStatRowDTO> queryArticleStats(ArticleStatsQuery query) {
        return call(() -> articleClient.queryArticleStats(query));
    }

    /**
     * 作者文章ID列表
     *
     * @param authorId 作者ID
     * @return ID 列表
     */
    public List<Long> getArticleIdsByAuthor(Long authorId) {
        return call(() -> articleClient.getArticleIdsByAuthor(authorId));
    }

    /**
     * 仪表盘内容统计
     *
     * @param authorId 作者ID（可空）
     * @return 统计
     */
    public DashboardContentStatsDTO getDashboardContentStats(Long authorId) {
        return call(() -> articleClient.getDashboardContentStats(authorId));
    }

    /**
     * 编辑者文章统计
     *
     * @param authorId 作者ID（可空）
     * @return 统计
     */
    public EditorArticleStatsDTO getEditorArticleStats(Long authorId) {
        return call(() -> articleClient.getEditorArticleStats(authorId));
    }

    // ==================== 系列读 ====================

    /**
     * 作者的全部系列
     *
     * @param authorId 作者ID
     * @return 系列列表
     */
    public List<SeriesVO> getAuthorSeries(Long authorId) {
        return call(() -> seriesClient.getAuthorSeries(authorId));
    }

    /**
     * 系列详情
     *
     * @param seriesId 系列ID
     * @return 系列详情
     */
    public SeriesVO getSeriesDetail(Long seriesId) {
        return call(() -> seriesClient.getSeriesDetail(seriesId));
    }

    /**
     * 系列内上一篇/下一篇
     *
     * @param seriesId  系列ID
     * @param articleId 当前文章ID
     * @return 导航
     */
    public SeriesVO.SeriesNav getPrevNextArticle(Long seriesId, Long articleId) {
        return call(() -> seriesClient.getPrevNextArticle(seriesId, articleId));
    }

    /**
     * 文章所属系列ID
     *
     * @param articleId 文章ID
     * @return 系列ID
     */
    public Long getArticleSeriesId(Long articleId) {
        return call(() -> seriesClient.getArticleSeriesId(articleId));
    }

    /**
     * 系列作者ID
     *
     * @param seriesId 系列ID
     * @return 作者ID
     */
    public Long getSeriesAuthorId(Long seriesId) {
        return call(() -> seriesClient.getSeriesAuthorId(seriesId));
    }

    /**
     * 作者的系列精简列表
     *
     * @param authorId 作者ID
     * @return 系列精简列表
     */
    public List<SeriesBriefDTO> getSeriesBriefByAuthor(Long authorId) {
        return call(() -> seriesClient.getSeriesBriefByAuthor(authorId));
    }

    // ==================== 标签/分类读 ====================

    /**
     * 全部标签
     *
     * @return 标签列表
     */
    public List<TagVO> getAllTags() {
        return resilience.executeContentRead(
                () -> call(tagCategoryClient::getAllTags),
                () -> Collections.<TagVO>emptyList());
    }

    /**
     * 热门标签
     *
     * @param limit      数量
     * @param categoryId 分类ID（可空）
     * @return 热门标签
     */
    public List<TagVO> getHotTags(int limit, Long categoryId) {
        return resilience.executeContentRead(
                () -> call(() -> tagCategoryClient.getHotTags(limit, categoryId)),
                () -> Collections.<TagVO>emptyList());
    }

    /**
     * 标签使用统计
     *
     * @param ids 文章ID集合
     * @return 统计
     */
    public List<TagUsageDTO> countTagUsage(Collection<Long> ids) {
        return call(() -> tagCategoryClient.countTagUsage(ids));
    }

    /**
     * 分类列表
     *
     * @return 分类列表
     */
    public List<CategoryVO> getCategoryList() {
        return resilience.executeContentRead(
                () -> call(tagCategoryClient::getCategoryList),
                () -> Collections.<CategoryVO>emptyList());
    }

    /**
     * 批量分类名
     *
     * @param ids 分类ID集合
     * @return id → 分类名
     */
    public Map<Long, String> getCategoryNames(Collection<Long> ids) {
        return call(() -> tagCategoryClient.getCategoryNames(ids));
    }

    // ==================== ES ====================

    /**
     * 搜索
     *
     * @param keyword  关键词
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @return ES 结果
     */
    public Map<String, Object> search(String keyword, int pageNum, int pageSize) {
        return call(() -> esClient.search(keyword, pageNum, pageSize));
    }

    /**
     * ES 文档总数
     *
     * @return 文档数
     */
    public long count() {
        Long value = call(esClient::count);
        return value == null ? 0L : value;
    }

    /**
     * 可索引文章数
     *
     * @return 可索引数
     */
    public long countIndexable() {
        Long value = call(esClient::countIndexable);
        return value == null ? 0L : value;
    }

    /**
     * 全量重建索引（长耗时，Feign 单独 600s 超时）
     *
     * @return 索引成功数
     */
    public int reindexAll() {
        Integer value = call(esClient::reindexAll);
        return value == null ? 0 : value;
    }

    /**
     * 单篇重建索引
     *
     * @param id 文章ID
     */
    public void indexById(Long id) {
        call(() -> esClient.indexById(id));
    }

    /**
     * 删除索引
     *
     * @param id 文章ID
     */
    public void deleteIndex(Long id) {
        call(() -> esClient.deleteById(id));
    }

    // ==================== 文章写 ====================

    /**
     * 新建草稿（作者身份由透传头决定，作者名/头像由 BFF 传入）
     *
     * @param param        草稿参数
     * @param authorName   作者名
     * @param authorAvatar 作者头像
     * @return 新文章ID
     */
    public Long createDraft(ArticleDraftParam param, String authorName, String authorAvatar) {
        return call(() -> articleClient.createDraft(param, authorName, authorAvatar));
    }

    /**
     * 更新草稿
     *
     * @param id    草稿ID
     * @param param 草稿参数
     */
    public void updateDraft(Long id, ArticleDraftParam param) {
        call(() -> articleClient.updateDraft(id, param));
    }

    /**
     * 发布草稿
     *
     * @param id                   草稿ID
     * @param scheduledPublishTime 定时发布时间（可空）
     * @return 发布结果
     */
    public ArticlePublishResultDTO publishDraft(Long id, LocalDateTime scheduledPublishTime) {
        String scheduled = scheduledPublishTime == null ? null : scheduledPublishTime.toString();
        return call(() -> articleClient.publishDraft(id, scheduled));
    }

    /**
     * 用户下架自己的文章
     *
     * @param id 文章ID
     */
    public void offlineArticle(Long id) {
        call(() -> articleClient.offlineArticle(id));
    }

    /**
     * 删除自己的文章
     *
     * @param id 文章ID
     */
    public void deleteOwnArticle(Long id) {
        call(() -> articleClient.deleteOwnArticle(id));
    }

    /**
     * 点赞/取消点赞
     *
     * @param id 文章ID
     */
    public void likeArticle(Long id) {
        call(() -> articleClient.likeArticle(id));
    }

    /**
     * 收藏/取消收藏
     *
     * @param id 文章ID
     * @return 收藏后的状态
     */
    public boolean favoriteArticle(Long id) {
        Boolean value = call(() -> articleClient.favoriteArticle(id));
        return Boolean.TRUE.equals(value);
    }

    /**
     * 版本回滚：把历史版本内容写回
     *
     * @param id              文章ID
     * @param title           标题
     * @param content         HTML 正文
     * @param contentMarkdown Markdown 正文
     */
    public void restoreVersionContent(Long id, String title, String content, String contentMarkdown) {
        ContentArticleClient.RestoreVersionRequest request =
                new ContentArticleClient.RestoreVersionRequest(title, content, contentMarkdown);
        call(() -> articleClient.restoreVersionContent(id, request));
    }

    /**
     * AI 摘要写回（系统调用，无需登录态）
     *
     * @param id      文章ID
     * @param summary 摘要
     */
    public void updateAiSummary(Long id, String summary) {
        ContentArticleClient.UpdateAiSummaryRequest request =
                new ContentArticleClient.UpdateAiSummaryRequest(summary);
        call(() -> articleClient.updateAiSummary(id, request));
    }

    /**
     * AI 风险写回（系统调用，无需登录态）
     *
     * @param id     文章ID
     * @param aiRisk 风险等级
     */
    public void updateAiRisk(Long id, String aiRisk) {
        ContentArticleClient.UpdateAiRiskRequest request =
                new ContentArticleClient.UpdateAiRiskRequest(aiRisk);
        call(() -> articleClient.updateAiRisk(id, request));
    }

    // ==================== 系列写 ====================

    /**
     * 创建系列
     *
     * @param param 创建参数
     * @return 系列精简信息
     */
    public SeriesBriefDTO createSeries(SeriesCreateParam param) {
        return call(() -> seriesClient.createSeries(param));
    }

    /**
     * 把文章加入系列
     *
     * @param seriesId  系列ID
     * @param articleId 文章ID
     */
    public void addArticleToSeries(Long seriesId, Long articleId) {
        call(() -> seriesClient.addArticle(seriesId, articleId));
    }
    // ==================== 版本（3F-5） ====================

    /**
     * 文章版本列表
     *
     * @param articleId 文章ID
     * @return 版本列表
     */
    public List<ArticleVersionVO> listArticleVersions(Long articleId) {
        return call(() -> articleClient.getArticleVersions(articleId));
    }

    /**
     * 版本详情
     *
     * @param versionId 版本ID
     * @return 版本详情
     */
    public ArticleVersionVO getArticleVersion(Long versionId) {
        return call(() -> articleClient.getArticleVersionDetail(versionId));
    }

    /**
     * 回滚到指定版本
     *
     * @param articleId 文章ID
     * @param versionId 目标版本ID
     */
    public void rollbackVersion(Long articleId, Long versionId) {
        call(() -> articleClient.rollbackArticleVersion(articleId, versionId));
    }
    // ==================== 统一解包 ====================

    /**
     * 调用内容域并解包 Result
     *
     * @param supplier Feign 调用
     * @param <T>      返回类型
     * @return 解包后的数据
     */
    private <T> T call(Supplier<Result<T>> supplier) {
        Result<T> result;
        try {
            result = supplier.get();
        } catch (RetryableException e) {
            log.warn("调用内容域超时: {}", e.getMessage());
            throw new RemoteServiceException("内容服务响应超时，请稍后重试");
        } catch (FeignException e) {
            log.warn("调用内容域失败: status={}, msg={}", e.status(), e.getMessage());
            throw new RemoteServiceException("内容服务暂时不可用，请稍后重试");
        }
        if (result == null) {
            throw new RemoteServiceException("内容服务暂时不可用，请稍后重试");
        }
        if (result.getCode() == null || result.getCode() != 200) {
            // 内容域业务异常（HTTP 200 + code≠200）：保留原始 msg 给前端
            throw new BusinessException(result.getMsg());
        }
        return result.getData();
    }
}
