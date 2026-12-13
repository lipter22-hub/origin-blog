package org.example.cmscontent.modules.series.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.example.cmscontent.modules.series.entity.Series;

/**
 * 文章系列 Mapper，提供基础 CRUD 操作
 * <p>
 * 复杂查询通过 Service 层 MyBatis-Plus QueryWrapper 完成
 * </p>
 */
@Mapper
public interface SeriesMapper extends BaseMapper<Series> {
}
