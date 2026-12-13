package org.example.cmscontent.modules.series.dto;

import lombok.Data;

/**
 * 系列查询参数
 * <p>
 * 管理端系列分页查询使用，支持关键词模糊搜索系列名称
 * </p>
 */
@Data
public class SeriesQueryParam {
    /** 关键词（模糊匹配系列名称） */
    private String keyword;
    /** 作者ID（筛选指定作者的系列） */
    private Long authorId;
    /** 页码（默认 1） */
    private Integer pageNum = 1;
    /** 每页条数（默认 10） */
    private Integer pageSize = 10;
}
