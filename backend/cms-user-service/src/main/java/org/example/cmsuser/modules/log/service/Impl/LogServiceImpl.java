package org.example.cmsuser.modules.log.service.Impl;

import org.example.cmsadmin.common.result.PageResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.example.cmsuser.modules.log.dto.LogQueryParam;
import org.example.cmsuser.modules.log.entity.Log;
import org.example.cmsuser.modules.log.mapper.LogMapper;
import org.example.cmsuser.modules.log.service.LogService;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;


@Service
@RequiredArgsConstructor
public class LogServiceImpl extends ServiceImpl<LogMapper, Log> implements LogService {

    private final LogMapper logMapper;

    /**
     * 分页查询日志
     *
     * @param param 查询参数
     * @return 日志分页结果
     */
    private IPage<Log> pageLogsRaw(LogQueryParam param) {
        Page<Log> page = new Page<>(param.getPageNum(), param.getPageSize());
        LambdaQueryWrapper<Log> wrapper = new LambdaQueryWrapper<>();

        // 模糊查询用户名、模块、操作类型
        wrapper.like(StringUtils.hasText(param.getUsername()), Log::getUsername, param.getUsername())
                .like(StringUtils.hasText(param.getModule()), Log::getModule, param.getModule())
                .like(StringUtils.hasText(param.getOperation()), Log::getOperation, param.getOperation())
                // 时间范围查询
                .ge(param.getStartTime() != null, Log::getCreateTime, param.getStartTime())
                .le(param.getEndTime() != null, Log::getCreateTime, param.getEndTime())
                // 默认按创建时间倒序
                .orderByDesc(Log::getCreateTime);

        return this.page(page, wrapper);
    }

    /**
     * 异步保存日志
     *
     * @param log 日志对象
     */
    @Async
    @Override
    public void saveAsync(Log log) {
        this.save(log);
    }



    /**
     * {@inheritDoc}
     *
     * <p>Wrapper added in phase 1.5: the public method returns PageResult,
     * while the query still uses MyBatis-Plus IPage internally.</p>
     */
    @Override
    public PageResult<Log> pageLogs(LogQueryParam param) {
        IPage<Log> __p = pageLogsRaw(param);
        return PageResult.of(__p.getRecords(), __p.getTotal(),
                __p.getCurrent(), __p.getSize());
    }
}
