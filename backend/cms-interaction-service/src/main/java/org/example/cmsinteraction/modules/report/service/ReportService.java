package org.example.cmsinteraction.modules.report.service;

import org.example.cmsadmin.common.result.PageResult;
import org.example.cmsinteraction.modules.report.entity.Report;

/**
 * 内容举报 Service 接口
 */
public interface ReportService {

    /**
     * 提交举报
     * <p>
     * 校验同一用户对同一目标不可重复举报，通过后写入举报记录
     * </p>
     *
     * @param reporterId 举报人ID
     * @param targetType 目标类型（ARTICLE / COMMENT）
     * @param targetId   目标ID
     * @param reason     举报原因
     */
    void submitReport(Long reporterId, String targetType, Long targetId, String reason);

    /**
     * 处理举报（管理员操作）
     *
     * @param id           举报ID
     * @param status       处理结果（1=已处理，2=已驳回）
     * @param handleResult 处理备注
     * @param handlerId    处理人ID
     */
    void handleReport(Long id, Integer status, String handleResult, Long handlerId);
    /**
     * 举报分页（管理端）
     *
     * <p>阶段 1.5：查询条件从控制器搬进服务，控制器不再拼 LambdaQueryWrapper / Page。</p>
     *
     * @param pageNum  页码
     * @param pageSize 每页条数
     * @param status   处理状态（null = 全部）
     * @return 分页结果
     */
    PageResult<Report> pageReports(int pageNum, int pageSize, Integer status);
}