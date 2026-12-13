package org.example.cmscontent.modules.series.dto;

import lombok.Data;

/**
 * 系列精简信息（供跨模块展示统计使用）
 *
 * <p>
 * 只有 id / 标题 / 文章数。系列表里的 description、cover、authorId、
 * sort、时间戳等字段不出去 —— 统计场景用不到。
 * </p>
 */
@Data
public class SeriesBriefDTO {

    /** 系列ID */
    private Long id;

    /** 系列标题 */
    private String title;

    /** 文章数（冗余字段，可能为 null） */
    private Integer articleCount;
}
