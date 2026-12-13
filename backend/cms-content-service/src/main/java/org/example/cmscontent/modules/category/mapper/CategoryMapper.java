package org.example.cmscontent.modules.category.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.example.cmscontent.modules.category.entity.Category;

import java.util.List;

@Mapper
public interface CategoryMapper extends BaseMapper<Category> {
//    @Select("SELECT * FROM cms_category WHERE deleted = 0 ORDER BY sort ASC")
    List<Category> selectAllOrderBySort();

    /**
     * 根据父级ID统计子级数量
     *
     * @param id 父级ID
     * @return 子级数量
     */
//    @Select("SELECT COUNT(*) FROM cms_category WHERE parent_id = #{id} AND deleted = 0")
    int countByParentId(Long id);
    /**
     * 分类下未删除文章数（内容域内部查询，替代主站 ArticleService.hasArticlesInCategory）
     *
     * <p>分类与文章同属内容域（同一 schema），允许直接查询 cms_article；
     * 3D 把 article 模块搬入后仍可保留本方法（避免跨模块 bean 依赖）。</p>
     *
     * @param categoryId 分类ID
     * @return 文章数
     */
    @Select("SELECT COUNT(*) FROM cms_article WHERE category_id = #{categoryId} AND deleted = 0")
    long countArticlesByCategoryId(@Param("categoryId") Long categoryId);
}
