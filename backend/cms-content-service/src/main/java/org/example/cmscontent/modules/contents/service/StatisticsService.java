package org.example.cmscontent.modules.contents.service;

import org.example.cmscontent.modules.contents.vo.ContentStatsVO;

public interface StatisticsService {

    /**
     * 获取内容统计数据
     *
     * @return
     */
    ContentStatsVO getContentStats();
}
