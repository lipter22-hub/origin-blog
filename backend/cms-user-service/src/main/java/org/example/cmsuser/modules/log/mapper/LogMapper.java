package org.example.cmsuser.modules.log.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.example.cmsuser.modules.log.entity.Log;

@Mapper
public interface LogMapper extends BaseMapper<Log> {
}
