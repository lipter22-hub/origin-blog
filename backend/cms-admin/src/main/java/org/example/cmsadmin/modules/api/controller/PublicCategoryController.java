package org.example.cmsadmin.modules.api.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsadmin.integration.content.ContentGateway;

import org.example.cmsadmin.modules.category.vo.CategoryVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户端分类公开 API
 *
 * 提供分类列表查询，用于首页分类标签云和导航栏分类下拉
 *
 */
@RestController
@RequestMapping("/public/categories")
@RequiredArgsConstructor
public class PublicCategoryController {

    /** 3F-3：内容域调用适配层 */
    private final ContentGateway contentGateway;

    /**
     * 获取所有启用的分类列表（扁平列表，非树形）
     * <p>
     * 用于首页右侧分类标签云展示，只返回 status=1（启用）的分类
     * </p>
     *
     * @return 分类列表
     */
    @GetMapping
    public Result<List<CategoryVO>> list() {
        // 阶段 1.5：Service 直接返回 VO，控制器不再碰 Category 实体、也不再自己映射
        return Result.success(contentGateway.getCategoryList());
    }
}
