package org.example.cmsinteraction.modules.report.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.example.cmsinteraction.modules.report.entity.Report;

/**
 * 内容举报 Mapper
 */
@Mapper
public interface ReportMapper extends BaseMapper<Report> {
}
