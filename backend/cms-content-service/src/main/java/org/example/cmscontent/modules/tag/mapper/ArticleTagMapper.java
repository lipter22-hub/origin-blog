package org.example.cmscontent.modules.tag.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.example.cmscontent.modules.tag.entity.ArticleTag;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Mapper
public interface ArticleTagMapper extends BaseMapper<ArticleTag> {

    /** 批量统计标签关联文章数（用于 article_count 同步） */
    @Select("<script>" +
            "SELECT tag_id, COUNT(*) AS cnt FROM cms_article_tag " +
            "WHERE tag_id IN " +
            "<foreach collection='tagIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>" +
            " GROUP BY tag_id" +
            "</script>")
    List<Map<String, Object>> countByTagIds(@Param("tagIds") Set<Long> tagIds);

    /** 批量插入文章-标签关联 */
    @Insert("<script>" +
            "INSERT INTO cms_article_tag (article_id, tag_id) VALUES " +
            "<foreach collection='list' item='item' separator=','>" +
            "(#{item.articleId}, #{item.tagId})" +
            "</foreach>" +
            "</script>")
    int insertBatch(@Param("list") List<ArticleTag> list);
}
