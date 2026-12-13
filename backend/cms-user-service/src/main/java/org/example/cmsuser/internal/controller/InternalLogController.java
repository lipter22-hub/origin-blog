package org.example.cmsuser.internal.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsuser.modules.log.entity.Log;
import org.example.cmsuser.modules.log.service.LogService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 内部操作日志接口（阶段 4.4-B，仅内网 HMAC 调用）。
 *
 * <p>主站 LogAspect 仍切主站控制器，但日志落库归 user-service；
 * 切面异步调用本接口写入，避免主站直连日志表。</p>
 */
@RestController
@RequestMapping("/internal/log")
@RequiredArgsConstructor
public class InternalLogController {

    private final LogService logService;

    /**
     * 异步保存一条操作日志
     *
     * @param log 日志实体（字段与主站 Log 一致）
     * @return 成功结果
     */
    @PostMapping
    public Result<Void> save(@RequestBody Log log) {
        logService.saveAsync(log);
        return Result.success();
    }
}
