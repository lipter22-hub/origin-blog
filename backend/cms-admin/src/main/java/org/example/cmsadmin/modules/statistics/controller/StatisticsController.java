package org.example.cmsadmin.modules.statistics.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.modules.statistics.service.AccessStatisticsService;
import org.example.cmsadmin.modules.statistics.vo.AccessStatsVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/statistics")
@RequiredArgsConstructor
public class StatisticsController {

    private final AccessStatisticsService accessStatisticsService;

    /**
     * 访问统计
     * @return
     */
    @GetMapping("/access")
    public Result<AccessStatsVO> getAccessStats() {
        return Result.success(accessStatisticsService.getAccessStats());
    }
}
