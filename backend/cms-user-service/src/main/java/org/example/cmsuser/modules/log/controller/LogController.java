package org.example.cmsuser.modules.log.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsuser.modules.log.dto.LogQueryParam;
import org.example.cmsuser.modules.log.entity.Log;
import org.example.cmsuser.modules.log.service.LogService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/log")
@RequiredArgsConstructor
public class LogController {
    private final LogService logService;

    @GetMapping("/page")
    public Result<PageResult<Log>> page(LogQueryParam param) {
        PageResult<Log> page = logService.pageLogs(param);
        return Result.success(page);
    }
}
