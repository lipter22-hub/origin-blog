package org.example.cmsuser.modules.statistics.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Mapper
public interface StatisticsAccessLogMapper {

//    @Select("SELECT COUNT(*) FROM cms_access_log WHERE DATE(access_time) = CURDATE()")
    Long getTodayPV();

//    @Select("SELECT COUNT(DISTINCT ip) FROM cms_access_log WHERE DATE(access_time) = CURDATE()")
    Long getTodayUV();

//    @Select("SELECT COUNT(*) FROM cms_access_log")
    Long getTotalPV();

//    @Select("SELECT ROUND(COUNT(CASE WHEN referer IS NULL OR referer = '' THEN 1 END) * 100.0 / COUNT(*), 1) " +
//            "FROM cms_access_log WHERE DATE(access_time) = CURDATE()")
    Double getTodayBounceRate();

//    @Select("SELECT COUNT(*) FROM cms_access_log WHERE DATE(access_time) = #{date}")
    Integer getPVByDate(LocalDate date);

//    @Select("SELECT COUNT(DISTINCT ip) FROM cms_access_log WHERE DATE(access_time) = #{date}")
    Integer getUVByDate(LocalDate date);

//    @Select("SELECT CASE " +
//            "WHEN referer IS NULL OR referer = '' THEN '直接访问' " +
//            "WHEN referer LIKE '%baidu.com%' THEN '百度' " +
//            "WHEN referer LIKE '%google.com%' THEN '谷歌' " +
//            "ELSE '其他来源' END AS source, COUNT(*) AS count " +
//            "FROM cms_access_log GROUP BY source")
    List<Map<String, Object>> getSourceDistribution();

//    @Select("SELECT page_url, COUNT(*) AS views FROM cms_access_log GROUP BY page_url ORDER BY views DESC LIMIT 10")
    List<Map<String, Object>> getHotPages();







    // ==================== 仪表盘 PV 读接口（Step 2b-4） ====================

    /**
     * 近 7 天每天 PV（供仪表盘访问趋势图）
     *
     * @return [{date: java.sql.Date, count: n}]
     */
    List<Map<String, Object>> selectLast7DaysPVTrend();

    /**
     * 今日指定文章集合的访问次数（"我的文章今日 PV"）
     *
     * @param articleIds 文章ID集合（调用方保证非空）
     * @return 次数
     */
    Long countTodayPVByArticleIds(@Param("articleIds") List<Long> articleIds);

    /**
     * 近 7 天指定文章集合每天访问次数（"我的文章访问趋势"）
     *
     * @param articleIds 文章ID集合（调用方保证非空）
     * @return [{date: java.sql.Date, count: n}]
     */
    List<Map<String, Object>> selectPVTrendByArticleIds(@Param("articleIds") List<Long> articleIds);
}
