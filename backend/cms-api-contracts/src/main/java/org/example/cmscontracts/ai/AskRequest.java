package org.example.cmscontracts.ai;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * RAG 问答的请求（跨服务传输）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AskRequest {

    /**
     * 用户问题（ai-service 内部会做 trim + 空校验）
     */
    private String question;
}
