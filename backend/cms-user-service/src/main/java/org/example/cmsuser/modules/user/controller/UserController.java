package org.example.cmsuser.modules.user.controller;

import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;

import org.example.cmsuser.common.annotation.Log;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsuser.common.utils.OssUploadUtil;
import org.example.cmsuser.modules.menu.service.MenuService;
import org.example.cmsuser.modules.menu.vo.MenuTreeVO;
import org.example.cmsuser.modules.user.dto.UserProfileUpdateDto;
import org.example.cmsuser.modules.user.dto.UserQueryParam;
import org.example.cmsuser.modules.user.entity.User;
import org.example.cmsuser.modules.user.service.UserService;
import org.example.cmsuser.modules.user.service.emailservice.EmailService;
import org.example.cmsuser.modules.user.vo.UserVO;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.util.StringUtils;
import org.springframework.validation.Errors;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;


@RestController
@RequestMapping("/user")          // 基础路径
@RequiredArgsConstructor
public class UserController {
    private final UserService userService;
    private final MenuService menuService;
    private final OssUploadUtil ossUploadUtil;
    private final EmailService emailService;


    /**
     * 分页获取用户列表
     *
     * @return
     */
    @GetMapping("/page")
    @Operation(summary = "获取用户列表")
    @PreAuthorize("hasRole('admin')")
    public Result<PageResult<UserVO>> page(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize, UserQueryParam param) {
        PageResult<UserVO> voPage = userService.pageUserVO(pageNum, pageSize, param);
        return Result.success(voPage);
    }


    /**
     * 获取当前登录用户的信息
     * 前端刷新用
     *
     * @return
     */
    @GetMapping("/info")
    public Result<Map<String, Object>> getUserInfo(@AuthenticationPrincipal UserDetails userDetails) {
        String username = userDetails.getUsername();
        User user = userService.getByUsername(username);
        if (user == null) {
            throw new BusinessException(404, "用户不存在");
        }
        user.setPassword(null); // 敏感信息过滤

        // 获取菜单树和权限
        List<MenuTreeVO> menus = menuService.getMenuTreeByRoleId(user.getRoleId());
        List<String> permissions = menuService.getPermissionsByRoleId(user.getRoleId()); // 需要实现

        Map<String, Object> data = new HashMap<>();
        data.put("user", user);
        data.put("menus", menus);
        data.put("permissions", permissions);
        return Result.success(data);
    }

    /**
     * 更新用户
     *
     * @param user
     * @return
     */
    @PutMapping("/update")
    @Log(module = "用户管理", value = "更新用户")
    @PreAuthorize("hasRole('admin')")
    public Result updateUser(@RequestBody User user) {
        userService.updateUser(user);
        return Result.success();
    }
    /**
     * 新增用户
     *
     * @param user
     * @return
     */
    @PostMapping("/add")
    @Log(module = "用户管理", value = "新增用户")
    @PreAuthorize("hasRole('admin')")
    public Result addUser(@RequestBody User user) {
        userService.addUser(user);
        return Result.success();
    }

    /**
     * 删除用户
     *
     * @param id
     * @return
     */
    @DeleteMapping("/{id}")
    @Log(module = "用户管理", value = "删除用户")
    @PreAuthorize("hasRole('admin')")
    public Result deleteUser(@PathVariable Integer id) {
        userService.deleteUser(id);
        return Result.success();
    }

    /**
     * 个人中心/更新当前用户信息
     *
     * @param updateDto
     * @return
     */
    @PutMapping("/profile")
    public Result updateProfile(@RequestBody UserProfileUpdateDto updateDto) {
        userService.updateCurrentUserProfile(updateDto);
        return Result.success();
    }

    /**
     * 个人中心/更新当前用户密码
     *
     * @param params
     * @return
     */
    @PutMapping("/password")
    public Result updatePassword(@RequestBody Map<String, String> params) {
        String oldPassword = params.get("oldPassword");
        String newPassword = params.get("newPassword");
        userService.updateCurrentUserPassword(oldPassword, newPassword);
        return Result.success();
    }


    /**
     * 发送修改密码的验证码
     *
     * @param params
     * @return
     */
    @PostMapping("/send-code")
    public Result sendCode(@RequestBody Map<String, String> params) {
        String email = params.get("email");
        if (!StringUtils.hasText(email)) {
            return Result.error("邮箱不能为空");
        }
        // 可增加频率限制（例如每分钟最多一次）
        emailService.sendVerificationCode(email);
        return Result.success();
    }

    /**
     * 修改密码
     * @param params
     * @return
     */
    @PostMapping("/update-password")
    public Result updatePasswordWithCode(@RequestBody Map<String, String> params) {
        String email = params.get("email");
        String code = params.get("code");
        String newPassword = params.get("newPassword");
        if (!StringUtils.hasText(email) || !StringUtils.hasText(code) || !StringUtils.hasText(newPassword)) {
            return Result.error("参数不完整");
        }
        // 校验验证码
        if (!emailService.verifyCode(email, code)) {
            return Result.error("验证码错误或已过期");
        }
        // 更新密码（需要根据邮箱找到用户）
        boolean success = userService.updatePasswordByEmail(email, newPassword);
        if (success) {
            return Result.success();
        } else {
            return Result.error("用户不存在");
        }
    }

    /**
     * 上传图片到阿里云OSS
     * @param file
     * @return
     */
    @PostMapping("/upload")
    public Result<Map<String, String>> uploadImg(@RequestParam("file") MultipartFile file) {
        // 1. 校验文件类型
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            return Result.error("只能上传图片文件");
        }
        // 2. 校验文件大小（2MB）
        if (file.getSize() > 2 * 1024 * 1024) {
            return Result.error("图片大小不能超过2MB");
        }
        // 3. 上传
        String url = ossUploadUtil.upload(file, "avatar");
        Map<String, String> data = new HashMap<>();
        data.put("url", url);
        return Result.success(data);
    }


}
