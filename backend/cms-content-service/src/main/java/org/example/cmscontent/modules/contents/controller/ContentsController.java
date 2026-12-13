package org.example.cmscontent.modules.contents.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.Result;
import org.example.cmscontent.modules.contents.service.StatisticsService;
import org.example.cmscontent.modules.contents.vo.ContentStatsVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/contents")
@RequiredArgsConstructor
public class ContentsController {

    private final StatisticsService statisticsService;

    /**
     * 获取内容统计数据
     *
     * @return
     */
    @GetMapping("/content")
    public Result<ContentStatsVO> getContentStats() {
        ContentStatsVO stats = statisticsService.getContentStats();
        return Result.success(stats);
    }
}
