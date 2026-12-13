package org.example.cmsinteraction.modules.report.controller;

import org.example.cmsadmin.common.exception.BusinessException;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsadmin.common.result.Result;
import org.example.cmsinteraction.modules.report.entity.Report;
import org.example.cmsinteraction.modules.report.service.ReportService;
import org.example.cmscommon.web.security.UserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 管理端举报管理 API
 * <p>
 * 提供举报列表分页查询和处理操作，仅 admin 角色可访问
 * </p>
 */
@RestController
@RequestMapping("/report")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    /**
     * 分页查询举报列表
     * <p>
     * 支持按状态筛选（status=0待处理/1已处理/2已驳回），默认按创建时间倒序
     * </p>
     *
     * @param pageNum  页码（默认1）
     * @param pageSize 每页条数（默认10）
     * @param status   状态筛选（可选）
     */
    @GetMapping("/page")
    public Result<PageResult<Report>> page(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) Integer status) {
        // 阶段 1.5：查询条件收进 Service，控制器不再拼 Wrapper / Page
        return Result.success(reportService.pageReports(pageNum, pageSize, status));
    }

    /**
     * 处理举报
     * <p>
     * 管理员标记举报为已处理或驳回，填写处理备注。
     * </p>
     *
     * @param id   举报ID
     * @param body { status: 1已处理/2已驳回, handleResult: 处理备注 }
     */
    @PutMapping("/{id}/handle")
    public Result<Void> handleReport(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long handlerId = getCurrentUserId();
        if (handlerId == null) throw new BusinessException(401, "请先登录");

        Integer status = body.get("status") instanceof Integer
                ? (Integer) body.get("status")
                : null;
        String handleResult = (String) body.get("handleResult");

        if (status == null || (status != 1 && status != 2)) {
            return Result.error("处理状态无效，仅支持 1(已处理) 或 2(已驳回)");
        }

        reportService.handleReport(id, status, handleResult, handlerId);
        return Result.success(null);
    }

    private Long getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal) {
            return ((UserPrincipal) authentication.getPrincipal()).getId();
        }
        return null;
    }
}
