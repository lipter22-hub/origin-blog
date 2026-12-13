package org.example.cmscontent.modules.series.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.example.cmscontent.modules.series.entity.SeriesArticle;

/**
 * 系列-文章关联 Mapper，提供基础 CRUD 操作
 */
@Mapper
public interface SeriesArticleMapper extends BaseMapper<SeriesArticle> {
}
