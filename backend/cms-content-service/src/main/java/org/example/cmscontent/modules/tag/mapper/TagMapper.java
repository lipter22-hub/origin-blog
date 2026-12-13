package org.example.cmscontent.modules.tag.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.example.cmscontent.modules.tag.entity.Tag;

import java.util.List;

@Mapper
public interface TagMapper extends BaseMapper<Tag> {

    /** 查询热门标签（按关联文章数降序，可选分类筛选） */
    @Select("<script>" +
            "SELECT DISTINCT t.* FROM cms_tag t " +
            "INNER JOIN cms_article_tag at ON t.id = at.tag_id " +
            "<if test='categoryId != null'>" +
            "  INNER JOIN cms_article a ON at.article_id = a.id AND a.category_id = #{categoryId} AND a.status = 1 AND a.deleted = 0 " +
            "</if>" +
            "ORDER BY t.article_count DESC LIMIT #{limit}" +
            "</script>")
    List<Tag> selectHotTags(@Param("limit") int limit, @Param("categoryId") Long categoryId);

    /** 查询文章的所有标签 */
    @Select("SELECT t.* FROM cms_tag t INNER JOIN cms_article_tag at ON t.id = at.tag_id WHERE at.article_id = #{articleId}")
    List<Tag> selectByArticleId(@Param("articleId") Long articleId);
}
