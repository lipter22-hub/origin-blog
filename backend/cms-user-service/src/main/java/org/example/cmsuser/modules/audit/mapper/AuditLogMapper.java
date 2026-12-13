package org.example.cmsuser.modules.audit.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.example.cmsuser.modules.audit.entity.AuditLog;

/**
 * 审核记录 Mapper
 * <p>
 * 继承 MyBatis-Plus BaseMapper，自动获得 CRUD 基础操作能力
 * </p>
 */
@Mapper
public interface AuditLogMapper extends BaseMapper<AuditLog> {
}