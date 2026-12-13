package org.example.cmscontent.modules.series.service;

import org.example.cmsadmin.common.result.PageResult;
import org.example.cmscontent.modules.series.dto.SeriesBriefDTO;
import org.example.cmscontent.modules.series.dto.SeriesCreateParam;
import org.example.cmscontent.modules.series.dto.SeriesQueryParam;
import org.example.cmscontent.modules.series.entity.Series;
import org.example.cmscontent.modules.series.entity.SeriesArticle;
import org.example.cmscontent.modules.series.vo.SeriesVO;

import java.util.List;

/**
 * 文章系列/专栏服务接口
 * <p>
 * 提供系列的 CRUD、文章归属管理、上一篇/下一篇导航等业务操作
 * </p>
 */
public interface SeriesService {

    // ==================== 系列 CRUD ====================

    /**
     * 分页查询系列列表（管理端用）
     *
     * @param param 查询参数（关键词、分页等）
     * @return 系列分页结果
     */
    PageResult<SeriesVO> pageSeries(SeriesQueryParam param);

    /**
     * 创建系列
     *
     * @param series 系列实体（title 必填）
     * @return 创建后的系列
     */
    SeriesBriefDTO createSeries(SeriesCreateParam param);

    /**
     * 更新系列信息
     *
     * @param series 系列实体（id 必填）
     */
    void updateSeries(Series series);

    /**
     * 删除系列（逻辑删除 + 同时删除关联的文章记录）
     *
     * @param id 系列ID
     */
    void deleteSeries(Long id);

    // ==================== 用户端查询 ====================

    /**
     * 获取指定作者的所有系列列表（用户端 Write 页面选择系列用）
     *
     * @param authorId 作者ID
     * @return 系列列表
     */
    List<SeriesVO> getAuthorSeries(Long authorId);

    /**
     * 获取系列详情（含文章列表，用户端系列页用）
     *
     * @param seriesId 系列ID
     * @return 系列详情 + 文章列表
     */
    SeriesVO getSeriesDetail(Long seriesId);

    /**
     * 获取某篇文章在同一系列中的上一篇和下一篇
     *
     * @param seriesId 系列ID
     * @param articleId 当前文章ID
     * @return { prev: {id, title} | null, next: {id, title} | null, seriesTitle, seriesId, totalCount }
     */
    SeriesVO.SeriesNav getPrevNextArticle(Long seriesId, Long articleId);

    // ==================== 系列文章管理 ====================

    /**
     * 将文章添加到系列
     * <p>
     * 自动设置 sort 为当前最大 sort + 1，同时更新 article_count
     * </p>
     *
     * @param seriesId 系列ID
     * @param articleId 文章ID
     */
    void addArticle(Long seriesId, Long articleId);

    /**
     * 从系列中移除文章
     * <p>
     * 同时更新 article_count（GREATEST(article_count - 1, 0)）
     * </p>
     *
     * @param seriesId 系列ID
     * @param articleId 文章ID
     */
    void removeArticle(Long seriesId, Long articleId);

    /**
     * 重排序系列中的文章
     *
     * @param seriesId 系列ID
     * @param articleIds 按新顺序排列的文章ID列表
     */
    void reorderArticles(Long seriesId, List<Long> articleIds);

    /**
     * 获取文章所属的系列ID（用于文章详情页判断是否显示系列导航）
     *
     * @param articleId 文章ID
     * @return 系列ID，null=不属于任何系列
     */
    Long getArticleSeriesId(Long articleId);

    /**
     * 查询某作者的系列精简列表（供 AI 助手等统计场景）
     *
     * <p>
     * 与已有的 {@link #getAuthorSeries(Long)} 的区别：那个返回 {@code SeriesVO}，
     * 会顺带查作者昵称头像（要跨模块调用户服务）；统计场景只需要
     * "系列名 + 文章数"，不需要作者信息，所以单独给一个轻量方法。
     * </p>
     *
     * @param authorId 作者ID
     * @return 系列精简列表（按 sort 升序）；无数据时返回空列表（不返回 null）
     */
    List<SeriesBriefDTO> getSeriesBriefByAuthor(Long authorId);
    /**
     * 查系列的作者ID（用于"只能操作自己的系列"这类权限判断）
     *
     * <p>
     * 阶段 1.5：取代 BFF 里的
     * {@code Series series = seriesService.getById(id); series.getAuthorId()} ——
     * 为了拿一个作者ID 而把整行 {@code cms_series} 交出去。
     * </p>
     *
     * @param seriesId 系列ID
     * @return 作者ID；系列不存在时返回 null
     */
    Long getSeriesAuthorId(Long seriesId);
}