package org.example.cmscontent.modules.article.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.example.cmscontent.modules.article.entity.ArticleFavorite;

/**
 * 文章收藏记录 Mapper，提供基础的 CRUD 操作
 */
@Mapper
public interface ArticleFavoriteMapper extends BaseMapper<ArticleFavorite> {
}