package org.example.cmscontent.modules.article.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.example.cmscontent.modules.article.dto.ArticleQueryParam;
import org.example.cmscontent.modules.article.dto.My_ArticleQueryParam;
import org.example.cmscontent.modules.article.entity.Article;
import org.example.cmscontent.modules.article.vo.ArticleVO;
import org.example.cmscontent.modules.article.dto.PublicArticleQueryParam;
import org.example.cmscontent.modules.article.vo.ArticlefavoritesAndlikeStatusVO;
import org.example.cmscontent.modules.article.vo.PublicArticleVO;
import org.example.cmscontent.modules.article.vo.TopAuthorVO;

import java.util.List;
import java.util.Map;

@Mapper
public interface ArticleMapper extends BaseMapper<Article> {


    /**
     * 分页查询文章列表
     *
     * @param param 查询参数
     * @return 文章分页结果
     */
    IPage<ArticleVO> selectArticleVOPage(Page<?> page, @Param("param") ArticleQueryParam param);

    /**
     * 根据ID查询文章详情
     *
     * @param id 文章ID
     * @return 文章详情
     */
    ArticleVO selectArticleDetail(Long id);

    /**
     * 公开文章阅读量自增（仅已发布且未删除的文章）
     *
     * @param id 文章ID
     * @return 受影响行数；0 表示文章不存在/未发布/已删除
     */
    int incrementPublicViews(@Param("id") Long id);

    /**
     * 查询文章当前阅读量
     *
     * @param id 文章ID
     * @return 阅读量；文章不存在时返回 null
     */
    Integer selectViews(@Param("id") Long id);

    /**
     * 根据分类ID统计 分类下的文章数  用于删除分类时判断
     *
     * @param id 分类ID
     * @return 文章数
     */
    int countByCategoryId(@Param("categoryId") Long id);

    /**
     * 分页查询当前用户发布的文章
     *
     * @param param 搜索参数
     * @return 文章列表
     */
    IPage<ArticleVO> selectMyArticles(Page<Article> page, @Param("param") My_ArticleQueryParam param, @Param("userId") Long userId);

    /**
     * 用户端分页查询已发布文章（状态=1）
     * <p>
     * 支持关键词搜索（模糊匹配标题和摘要）、分类筛选，
     * 返回 PublicArticleVO 不含管理端字段
     * </p>
     *
     * @param page  分页对象
     * @param param 用户端查询参数（keyword、categoryId、分页）
     * @return 公开文章分页结果
     */
    IPage<PublicArticleVO> selectPublicArticles(Page<?> page, @Param("param") PublicArticleQueryParam param,
                                                @Param("authorIds") List<Long> authorIds);

    /**
     * 查询热门文章 Top10（按阅读量降序，仅已发布状态）
     *
     * @return 热门文章列表
     */
    List<PublicArticleVO> selectHotArticles();

    /**
     * 用户端查询文章详情（含作者头像，仅已发布状态）
     *
     * @param id 文章ID
     * @return 公开文章详情，不存在或未发布时返回 null
     */
    PublicArticleVO selectPublicArticleDetail(@Param("id") Long id);

    /**
     * 查询活跃作者 Top10（按已发布文章数降序）
     *
     * @return 活跃作者列表
     */
    List<TopAuthorVO> selectTopAuthors();

    /**
     * 按作者ID分页查询已发布文章（个人中心用）
     */
    IPage<PublicArticleVO> selectPublicArticlesByAuthor(Page<?> page, @Param("authorId") Long authorId);

    /**
     * 分页查询用户收藏的文章
     */
    IPage<PublicArticleVO> selectFavoriteArticles(Page<?> page, @Param("userId") Long userId);

    /** 按标签筛选文章 */
    IPage<PublicArticleVO> selectByTag(Page<?> page, @Param("tagId") Long tagId);

    /** 查询用户的草稿列表 */
    IPage<PublicArticleVO> selectDraftsByAuthor(Page<?> page, @Param("authorId") Long authorId);

    // ==================== 仪表盘/统计页聚合读（Step 2b-4，防止拆服务后多次远程调用） ====================

    /**
     * 全站文章总数（deleted=0，含草稿/下架）
     *
     * @return 篇数
     */
    long countAllForDashboard();

    /**
     * 全站近 7 天每天新建文章数
     *
     * @return [{date: java.sql.Date, count: n}]
     */
    List<Map<String, Object>> selectLast7DaysCreatedTrend();

    /**
     * 某作者近 7 天每天新建文章数
     *
     * @param authorId 作者ID
     * @return [{date: java.sql.Date, count: n}]
     */
    List<Map<String, Object>> selectLast7DaysCreatedTrendByAuthor(@Param("authorId") Long authorId);

    /**
     * 某作者本月新建文章数
     *
     * @param authorId 作者ID
     * @return 篇数
     */
    long countMonthlyByAuthor(@Param("authorId") Long authorId);

    /**
     * 某作者文章总阅读量（SUM(views)）
     *
     * @param authorId 作者ID
     * @return 总阅读量
     */
    long sumViewsByAuthor(@Param("authorId") Long authorId);

    /**
     * 某作者文章的分类分布（分类名 + 篇数）
     *
     * @param authorId 作者ID
     * @return [{name, value}]
     */
    List<Map<String, Object>> selectCategoryDistributionByAuthor(@Param("authorId") Long authorId);

    /**
     * 某作者阅读量 Top10（含分类名；作者名用文章上的快照列，不 JOIN cms_user）
     *
     * @param authorId 作者ID
     * @return [{id, title, views, categoryName, authorName}]
     */
    List<Map<String, Object>> selectTopArticlesByAuthor(@Param("authorId") Long authorId);

    /**
     * 查询文章收藏和点赞状态
     *
     * @param articleId 文章ID
     * @param userId 用户ID
     * @return 文章收藏和点赞状态
     */
    ArticlefavoritesAndlikeStatusVO selectArticlefavoritesAndlikeStatus( @Param("userId") Long userId,@Param("articleId") Long articleId);
}
