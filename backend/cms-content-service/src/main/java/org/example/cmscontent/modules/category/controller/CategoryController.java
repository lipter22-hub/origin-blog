package org.example.cmscontent.modules.category.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.Result;
import org.example.cmscontent.modules.category.entity.Category;
import org.example.cmscontent.modules.category.service.CategoryService;
import org.example.cmscontent.modules.category.vo.CategoryTreeVO;
import org.example.cmscontent.modules.category.vo.CategoryVO;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/category")
@RequiredArgsConstructor
public class CategoryController {
    private final CategoryService categoryService;


    /**
     * 获取分类列表
     *
     * @return
     */
    @GetMapping("/list")
    public Result<List<CategoryVO>> list() {
        // 直接复用带缓存的分类列表（返回 id + name 的 VO），不再自己 list + map
        return Result.success(categoryService.getCategoryList());
    }

    /**
     * 获取分类树
     *
     * @param name   分类名称
     * @param status 分类状态
     * @return 分类树
     */
    @GetMapping("/tree")
    public Result<List<CategoryTreeVO>> tree(@RequestParam(required = false) String name, @RequestParam(required = false) Integer status) {
        List<CategoryTreeVO> tree = categoryService.getCategoryTree(name, status);
        return Result.success(tree);
    }

    /**
     * 根据ID查询详情
     *
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    public Result<Category> get(@PathVariable Long id) {
        Category category = categoryService.getCategory(id);
        return Result.success(category);
    }

    /**
     * 新增分类
     *
     * @param category
     * @return
     */
    @PostMapping
    public Result save(@RequestBody Category category) {
        categoryService.createCategory(category);
        return Result.success();
    }

    /**
     * 修改分类
     *
     * @param category
     * @return
     */
    @PutMapping
    public Result update(@RequestBody Category category) {
        categoryService.updateCategory(category);
        return Result.success();
    }

    /**
     * 删除分类
     *
     * @param id
     * @return
     */
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Long id) {
        categoryService.deleteById(id);
        return Result.success();
    }



}
