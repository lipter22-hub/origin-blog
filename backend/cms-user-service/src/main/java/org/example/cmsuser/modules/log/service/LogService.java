package org.example.cmsuser.modules.log.service;

import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsuser.modules.log.dto.LogQueryParam;
import org.example.cmsuser.modules.log.entity.Log;

public interface LogService {
    /**
     * 分页查询日志
     *
     * @param param
     * @return
     */
    PageResult<Log> pageLogs(LogQueryParam param);

    /**
     * 异步保存日志
     *
     * @param log
     */
    void saveAsync(Log log);
}
