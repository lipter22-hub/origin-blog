package org.example.cmscontent.internal.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 内部接口的小请求体（3F-1）
 *
 * <p>只放"参数很少、不值得各建一个文件"的请求体；复杂查询参数复用业务 DTO。</p>
 */
public final class InternalRequests {

    private InternalRequests() {
        // 容器类
    }

    /** AI 摘要写回请求 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateAiSummaryRequest {
        /** AI 生成的摘要 */
        private String summary;
    }

    /** AI 风险等级写回请求 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateAiRiskRequest {
        /** AI 风险等级：LOW / MIDDLE / HIGH */
        private String aiRisk;
    }

    /** 版本回滚写入正文请求 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RestoreVersionRequest {
        /** 标题 */
        private String title;
        /** HTML 正文 */
        private String content;
        /** Markdown 正文 */
        private String contentMarkdown;
    }
}
