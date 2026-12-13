package org.example.cmscontracts.ai;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 重建任务受理结果（跨服务传输）
 *
 * <p>ai-service 受理后立刻返回，主站据此拼出 202 响应给前端。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReindexAccepted {

    /**
     * 任务 ID（主站用它拼 statusUrl，前端靠它轮询）
     */
    private String taskId;

    /**
     * 候选文章篇数
     */
    private long total;

    /**
     * 初始状态（固定 RUNNING）
     */
    private String status;
}
