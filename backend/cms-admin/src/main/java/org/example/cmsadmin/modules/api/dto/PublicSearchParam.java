package org.example.cmsadmin.modules.api.dto;

import lombok.Data;

/**
 * 搜索参数 DTO
 * <p>
 * 用于搜索页面，支持按关键词搜索文章并高亮匹配内容
 * </p>
 */
@Data
public class PublicSearchParam {
    /** 搜索关键词（必填） */
    private String keyword;
    /** 当前页码，默认第1页 */
    private Integer pageNum = 1;
    /** 每页条数，默认10条 */
    private Integer pageSize = 10;
}