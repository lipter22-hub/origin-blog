package org.example.cmscontent.modules.contents.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface StatisticsMapper {

    // 获取文章总数、总阅读量、平均阅读量
    @Select("SELECT COUNT(*) as totalArticles, SUM(views) as totalViews, AVG(views) as avgViews FROM cms_article WHERE deleted = 0")
    Map<String, Object> getArticleSummary();

    // 获取本月发布文章数
    @Select("SELECT COUNT(*) FROM cms_article WHERE deleted = 0 AND YEAR(create_time) = YEAR(CURDATE()) AND MONTH(create_time) = MONTH(CURDATE())")
    Long getMonthlyArticleCount();

    // 近30天每日发布文章数（按日期分组）
    @Select("SELECT DATE(create_time) as date, COUNT(*) as count FROM cms_article WHERE deleted = 0 AND create_time >= DATE_SUB(CURDATE(), INTERVAL 30 DAY) GROUP BY DATE(create_time) ORDER BY date")
    List<Map<String, Object>> getLast30DaysTrend();

    // 各分类文章数量（用于饼图）
    @Select("SELECT c.name, COUNT(a.id) as value FROM cms_article a LEFT JOIN cms_category c ON a.category_id = c.id WHERE a.deleted = 0 GROUP BY c.id")
    List<Map<String, Object>> getCategoryStats();

    // 阅读量 TOP10 文章
    @Select("SELECT a.id, a.title, a.views, c.name as categoryName, a.author_name as authorName " +
            "FROM cms_article a " +
            "LEFT JOIN cms_category c ON a.category_id = c.id " +
            "WHERE a.deleted = 0 " +
            "ORDER BY a.views DESC LIMIT 10")
    List<Map<String, Object>> getTopArticles();

    @Select("SELECT COUNT(*) as totalArticles, COALESCE(SUM(views), 0) as totalViews, AVG(views) as avgViews FROM cms_article WHERE deleted = 0 AND author_id = #{userId}")
    Map<String, Object> getEditorArticleSummary(Long userId);

    @Select("SELECT COUNT(*) FROM cms_article WHERE deleted = 0 AND author_id = #{userId} AND YEAR(create_time) = YEAR(CURDATE()) AND MONTH(create_time) = MONTH(CURDATE())")
    Long getEditorMonthlyArticleCount(Long userId);

    @Select("SELECT DATE(create_time) as date, COUNT(*) as count FROM cms_article WHERE deleted = 0 AND author_id = #{userId} AND create_time >= DATE_SUB(CURDATE(), INTERVAL 30 DAY) GROUP BY DATE(create_time) ORDER BY date")
    List<Map<String, Object>> getEditorLast30DaysTrend(Long userId);

    @Select("SELECT c.name, COUNT(a.id) as value FROM cms_article a LEFT JOIN cms_category c ON a.category_id = c.id WHERE a.deleted = 0 AND a.author_id = #{userId} GROUP BY c.id")
    List<Map<String, Object>> getEditorCategoryStats(Long userId);

    @Select("SELECT a.id, a.title, a.views, c.name as categoryName, a.author_name as authorName " +
            "FROM cms_article a " +
            "LEFT JOIN cms_category c ON a.category_id = c.id " +
            "WHERE a.deleted = 0 AND a.author_id = #{userId} " +
            "ORDER BY a.views DESC LIMIT 10")
    List<Map<String, Object>> getEditorTopArticles(Long userId);

    @Select("SELECT CASE status WHEN 0 THEN '草稿' WHEN 1 THEN '已发布' WHEN 2 THEN '已下架' END as name, COUNT(*) as value FROM cms_article WHERE deleted = 0 GROUP BY status")
    List<Map<String, Object>> getArticleStatusBreakdown();

    @Select("SELECT CASE status WHEN 0 THEN '草稿' WHEN 1 THEN '已发布' WHEN 2 THEN '已下架' END as name, COUNT(*) as value FROM cms_article WHERE deleted = 0 AND author_id = #{userId} GROUP BY status")
    List<Map<String, Object>> getEditorArticleStatusBreakdown(Long userId);

    @Select("SELECT c.name, COALESCE(ROUND(AVG(a.views)), 0) as value FROM cms_article a LEFT JOIN cms_category c ON a.category_id = c.id WHERE a.deleted = 0 GROUP BY c.id")
    List<Map<String, Object>> getCategoryAvgViews();

    @Select("SELECT c.name, COALESCE(ROUND(AVG(a.views)), 0) as value FROM cms_article a LEFT JOIN cms_category c ON a.category_id = c.id WHERE a.deleted = 0 AND a.author_id = #{userId} GROUP BY c.id")
    List<Map<String, Object>> getEditorCategoryAvgViews(Long userId);
}
