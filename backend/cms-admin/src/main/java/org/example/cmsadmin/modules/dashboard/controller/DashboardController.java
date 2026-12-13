package org.example.cmsadmin.modules.dashboard.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.modules.dashboard.service.DashboardService;
import org.example.cmsadmin.modules.dashboard.vo.DashboardStatsVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/dashboard")
@RequiredArgsConstructor
public class DashboardController {
    private final DashboardService dashboardService;

    @GetMapping("/stats")
    public Result<DashboardStatsVO> getStats() {
        return Result.success(dashboardService.getDashboardStats());
    }
}
