package org.example.cmscontent.modules.page.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmscontent.modules.page.dto.PageQueryParam;
import org.example.cmscontent.modules.page.entity.CmsPage;
import org.example.cmscontent.modules.page.service.PageService;
import org.example.cmscontent.modules.page.vo.PageVO;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 页面管理接口（内容域）。
 *
 * <p>3G 切换后 /page/** 由内容域承接；补齐详情 / 新增 / 修改 / 删除，
 * 修复前端「页面管理-编辑」调用不存在的接口导致 500 的问题。</p>
 */
@RestController
@RequestMapping("/page")
@RequiredArgsConstructor
public class PageController {

    private final PageService pageService;

    /**
     * 分页查询页面
     *
     * @param param 查询参数
     * @return 页面分页结果
     */
    @GetMapping("/page")
    public Result<PageResult<PageVO>> page(PageQueryParam param) {
        PageResult<PageVO> page = pageService.pagePages(param);
        return Result.success(page);
    }

    /**
     * 根据 ID 查询页面详情
     *
     * @param id 页面 ID
     * @return 页面详情
     */
    @GetMapping("/{id}")
    public Result<PageVO> get(@PathVariable Long id) {
        return Result.success(pageService.getPageById(id));
    }

    /**
     * 新增页面
     *
     * @param page 页面实体
     * @return 操作结果
     */
    @PostMapping
    public Result save(@RequestBody CmsPage page) {
        pageService.addPage(page);
        return Result.success();
    }

    /**
     * 修改页面
     *
     * @param page 页面实体
     * @return 操作结果
     */
    @PutMapping
    public Result update(@RequestBody CmsPage page) {
        pageService.updatePage(page);
        return Result.success();
    }

    /**
     * 删除页面
     *
     * @param id 页面 ID
     * @return 操作结果
     */
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Long id) {
        pageService.deletePage(id);
        return Result.success();
    }
}
