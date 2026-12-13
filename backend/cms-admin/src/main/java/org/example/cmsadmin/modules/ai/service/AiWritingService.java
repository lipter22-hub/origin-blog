package org.example.cmsadmin.modules.ai.service;

/**
 * AI 写作服务接口
 * <p>
 * 提供标题建议、润色、扩写、缩写、改语气、智能续写等 AI 写作辅助功能。
 * 所有方法同步返回（依赖前端 loading 状态），调用方自行控制超时。
 * </p>
 */
public interface AiWritingService {

    /**
     * 执行 AI 写作操作
     *
     * @param action  操作类型：title_suggest / polish / expand / condense / tone / continue / assistant
     * @param content 输入文本（选中文本或全文）
     * @param options 可选参数（如 tone 操作的语气类型：professional/casual/inspirational）
     * @return AI 生成的文本
     * @throws org.example.cmsadmin.common.exception.BusinessException 输入为空、或上游模型调用失败时抛出。
     *         <p>
     *         调用失败一律抛异常而不是返回兜底文案：返回兜底字符串会让调用方无法区分
     *         "真拿到了 AI 输出"和"调用失败了"，错误文案可能被当成正常结果继续往下流转
     *         （例如情感分析把它当成分析结果写库）。
     *         </p>
     */
    String execute(String action, String content, String options);

    /**
     * 流式执行 AI 写作操作（仅 assistant 模式支持）
     *
     * @param content 用户问题
     * @return 逐 token 流式输出
     */
    reactor.core.publisher.Flux<String> streamAssistant(String content);
}
