package org.example.cmsuser.modules.menu.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsuser.modules.menu.entity.Menu;
import org.example.cmsuser.modules.menu.service.MenuService;
import org.example.cmsuser.modules.menu.vo.MenuTreeVO;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/menu")
@RequiredArgsConstructor
public class MenuController {
    private final MenuService menuService;

    /**
     * 获取菜单树/查询菜单树
     *
     * @param name
     * @param type
     * @param status
     * @return
     */
    @GetMapping("/tree")
    @PreAuthorize("hasRole('admin')")
    public Result<List<MenuTreeVO>> getMenuTree(@RequestParam(required = false) String name,
                                                @RequestParam(required = false) Integer type,
                                                @RequestParam(required = false) Integer status) {
        List<MenuTreeVO> tree = menuService.getMenuTree(name,type,status);
        return Result.success(tree);
    }

    /**
     * 获取菜单详情
     *
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('admin')")
    public Result<Menu> getMenuDetail(@PathVariable Long id) {
        Menu menu = menuService.getMenuDetail(id);
        return Result.success(menu);
    }

    /**
     * 添加菜单
     *
     * @param menu
     * @return
     */
    @PostMapping
    @PreAuthorize("hasRole('admin')")
    public Result addMenu(@RequestBody Menu menu) {
        menuService.addMenu(menu);
        return Result.success();
    }

    /**
     * 修改菜单
     *
     * @param menu
     * @return
     */
    @PutMapping
    @PreAuthorize("hasRole('admin')")
    public Result updateMenu(@RequestBody Menu menu) {
        menuService.updateMenu(menu);
        return Result.success();
    }

    /**
     * 删除菜单
     *
     * @param id
     * @return
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('admin')")
    public Result deleteMenu(@PathVariable Long id) {
        menuService.deleteMenu(id);
        return Result.success();
    }
}
