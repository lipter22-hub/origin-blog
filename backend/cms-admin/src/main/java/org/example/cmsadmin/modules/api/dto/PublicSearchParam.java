package org.example.cmsadmin.modules.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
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
    @NotNull(message = "页码不能为空")
    @Min(value = 1, message = "页码最小为 1")
    @Max(value = 10000, message = "页码最大为 10000")
    private Integer pageNum = 1;
    /** 每页条数，默认10条 */
    @NotNull(message = "每页条数不能为空")
    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = 100, message = "每页条数最大为 100")
    private Integer pageSize = 10;
}
