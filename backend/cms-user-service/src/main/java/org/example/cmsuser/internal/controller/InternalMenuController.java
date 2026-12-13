package org.example.cmsuser.internal.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsuser.modules.menu.service.MenuService;
import org.example.cmsuser.modules.menu.vo.MenuTreeVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 内部菜单接口（阶段 4.4-B，仅内网 HMAC 调用）。
 *
 * <p>管理端登录后需要按角色返回菜单树/权限；菜单数据归 user-service，
 * admin BFF 通过本接口取数，不再直连菜单表。</p>
 */
@RestController
@RequestMapping("/internal/menu")
@RequiredArgsConstructor
public class InternalMenuController {

    private final MenuService menuService;

    /**
     * 按角色取菜单树（管理端登录 / 动态路由）
     *
     * @param roleId 角色 ID
     * @return 菜单树
     */
    @GetMapping("/tree-by-role/{roleId}")
    public Result<List<MenuTreeVO>> getMenuTreeByRoleId(@PathVariable Long roleId) {
        return Result.success(menuService.getMenuTreeByRoleId(roleId));
    }
}
