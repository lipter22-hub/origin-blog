package org.example.cmsuser.modules.dept.controller;

import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsuser.modules.dept.entity.Dept;
import org.example.cmsuser.modules.dept.service.DeptService;
import org.example.cmsuser.modules.dept.vo.DeptSimpleVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/dept")          // 基础路径
@RequiredArgsConstructor
public class DeptController {
    private final DeptService deptService;

    /**
     * 获取部门列表
     *
     * @return
     */
    @GetMapping("/list")
    public Result<List<DeptSimpleVO>> list() {
        return Result.success(deptService.listSimple());
    }
}
