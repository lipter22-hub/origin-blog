package org.example.cmsinteraction.modules.readhistory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.example.cmsinteraction.modules.readhistory.entity.ReadHistory;

import java.util.List;
import java.util.Map;

/**
 * 阅读历史 Mapper
 */
@Mapper
public interface ReadHistoryMapper extends BaseMapper<ReadHistory> {

    /**
     * 查询用户最近阅读的文章（去重，每篇文章只保留最近一次阅读）
     *
     * @param userId 用户ID
     * @param limit  返回条数
     * @return 文章简要信息列表
     */
    @Select("SELECT h.article_id AS id, " +
            "       MAX(h.article_title) AS title, " +
            "       MAX(h.article_cover) AS `cover`, " +
            "       MAX(h.read_time) AS last_read " +
            "FROM cms_read_history h " +
            "WHERE h.user_id = #{userId} " +
            "GROUP BY h.article_id " +
            "ORDER BY last_read DESC " +
            "LIMIT #{limit}")
    List<Map<String, Object>> selectRecentReads(@Param("userId") Long userId, @Param("limit") int limit);
}
