package org.example.cmsinteraction.modules.report.service.Impl;

import org.example.cmsadmin.common.result.PageResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.example.cmsadmin.common.exception.BusinessException;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.example.cmsinteraction.modules.report.entity.Report;
import org.example.cmsinteraction.modules.report.mapper.ReportMapper;
import org.example.cmsinteraction.modules.report.service.ReportService;
import org.springframework.stereotype.Service;

/**
 * 内容举报 Service 实现
 */
@Service
@RequiredArgsConstructor
public class ReportServiceImpl extends ServiceImpl<ReportMapper, Report> implements ReportService {

    /**
     * 提交举报
     * <p>
     * 校验同一用户对同一目标不可重复举报（已存在 status=0 待处理记录时拒绝），
     * 通过后写入举报记录
     * </p>
     *
     * @param reporterId 举报人ID
     * @param targetType 目标类型（ARTICLE / COMMENT）
     * @param targetId   目标ID
     * @param reason     举报原因
     */
    @Override
    public void submitReport(Long reporterId, String targetType, Long targetId, String reason) {
        // 检查是否已举报过（同一人对同一目标，status=0待处理）
        long count = count(new LambdaQueryWrapper<Report>()
                .eq(Report::getReporterId, reporterId)
                .eq(Report::getTargetType, targetType)
                .eq(Report::getTargetId, targetId)
                .eq(Report::getStatus, 0));
        if (count > 0) {
            throw new BusinessException("您已举报过该内容，请等待处理结果");
        }

        Report report = new Report();
        report.setReporterId(reporterId);
        report.setTargetType(targetType);
        report.setTargetId(targetId);
        report.setReason(reason);
        report.setStatus(0);  // 待处理
        save(report);
    }

    /**
     * 处理举报（管理员操作）
     * <p>
     * 更新举报状态、处理结果备注和处理人ID
     * </p>
     *
     * @param id           举报ID
     * @param status       处理结果（1=已处理，2=已驳回）
     * @param handleResult 处理备注
     * @param handlerId    处理人ID
     */
    @Override
    public void handleReport(Long id, Integer status, String handleResult, Long handlerId) {
        Report report = getById(id);
        if (report == null) {
            throw new BusinessException("举报记录不存在");
        }
        if (report.getStatus() != 0) {
            throw new BusinessException("该举报已处理过");
        }
        report.setStatus(status);
        report.setHandleResult(handleResult);
        report.setHandlerId(handlerId);
        updateById(report);
    }
    /**
     * {@inheritDoc}
     */
    private IPage<Report> pageReportsRaw(int pageNum, int pageSize, Integer status) {
        LambdaQueryWrapper<Report> wrapper = new LambdaQueryWrapper<Report>()
                .orderByDesc(Report::getCreateTime);
        if (status != null) {
            wrapper.eq(Report::getStatus, status);
        }
        return page(new Page<>(pageNum, pageSize), wrapper);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Wrapper added in phase 1.5: the public method returns PageResult,
     * while the query still uses MyBatis-Plus IPage internally.</p>
     */
    @Override
    public PageResult<Report> pageReports(int pageNum, int pageSize, Integer status) {
        IPage<Report> __p = pageReportsRaw(pageNum, pageSize, status);
        return PageResult.of(__p.getRecords(), __p.getTotal(),
                __p.getCurrent(), __p.getSize());
    }
}
