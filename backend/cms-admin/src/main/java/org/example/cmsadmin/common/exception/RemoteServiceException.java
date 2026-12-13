package org.example.cmsadmin.common.exception;

/**
 * 下游服务不可用异常（阶段 5.2）。
 *
 * <p>与业务异常区分：内容域返回 HTTP 200 + code≠200 仍是 {@link BusinessException}（保留原文案）；
 * 只有连接失败/超时/无响应才抛本异常。熔断器只把本异常记为失败，业务错误不会误开熔断。</p>
 */
public class RemoteServiceException extends BusinessException {

    /** 下游不可用的统一业务码 */
    public static final int CODE = 503;

    /**
     * 构造下游不可用异常
     *
     * @param message 友好提示
     */
    public RemoteServiceException(String message) {
        super(CODE, message);
    }
}
