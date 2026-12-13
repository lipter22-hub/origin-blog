package org.example.cmscontent.exception;

import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.example.cmsadmin.common.exception.BusinessException;
import org.example.cmsadmin.common.result.Result;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

/**
 * 全局异常处理（Step 3：随内容域控制器从主站迁移）
 *
 * <p>
 * 内容域 controller 抛出的 {@link BusinessException} 要转成统一 {@code Result} JSON，
 * 否则前端拿到 500 页面而不是业务提示。注意：业务异常沿用主站约定，
 * **HTTP 200 + body 里的 code**（CLAUDE 规则 24）。
 * </p>
 */
@Slf4j
@RestControllerAdvice
public class ContentGlobalExceptionHandler {

    /**
     * 处理自定义业务异常
     *
     * @param e 业务异常
     * @return 统一结果
     */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusinessException(BusinessException e) {
        return Result.error(e.getCode(), e.getMessage());
    }

    /**
     * 处理参数校验异常（@Valid）
     *
     * @param e 校验异常
     * @return 统一结果
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleMethodArgumentNotValidException(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        return Result.error(400, message);
    }

    /**
     * 处理表单绑定异常
     *
     * @param e 绑定异常
     * @return 统一结果
     */
    @ExceptionHandler(BindException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleBindException(BindException e) {
        String message = e.getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        return Result.error(400, message);
    }

    /**
     * 处理认证异常
     *
     * @param e 认证异常
     * @return 统一结果
     */
    @ExceptionHandler(AuthenticationException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public Result<Void> handleAuthenticationException(AuthenticationException e) {
        return Result.error(401, "未登录或登录已过期");
    }

    /**
     * 处理权限异常
     *
     * @param e 权限异常
     * @return 统一结果
     */
    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public Result<Void> handleAccessDeniedException(AccessDeniedException e) {
        return Result.error(403, "无权限访问");
    }

    /**
     * 处理下游服务（主站/用户域）Feign 调用异常
     *
     * @param e Feign 异常
     * @return 友好提示
     */
    @ExceptionHandler(FeignException.class)
    public Result<Void> handleFeignException(FeignException e) {
        log.warn("下游服务调用失败: status={}, msg={}", e.status(), e.getMessage());
        return Result.error("依赖服务暂时不可用，请稍后再试");
    }

    /**
     * 兜底异常
     *
     * @param e 未捕获异常
     * @return 统一结果
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Result<Void> handleException(Exception e) {
        log.error("内容域未处理异常", e);
        return Result.error(500, "系统内部错误");
    }
}
