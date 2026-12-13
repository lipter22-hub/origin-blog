package org.example.cmsgateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * 网关统一错误处理（阶段 3.3）
 *
 * <h3>为什么需要它</h3>
 * <p>
 * 网关自身出错时（下游挂了 / 超时 / 路由异常），Spring Cloud Gateway 默认返回的是一个
 * 纯文本 500/503 页面。前端拦截器只认 {@code {code,msg,data}} 这个形状，
 * 不统一的话用户看到的是"空白页 + 控制台报错"。
 * </p>
 *
 * <h3>映射规则</h3>
 * <table>
 *   <tr><th>异常</th><th>返回</th><th>含义</th></tr>
 *   <tr><td>连接失败 / 下游不可用</td><td>502</td><td>网关没问题，是后端服务连不上</td></tr>
 *   <tr><td>响应超时</td><td>504</td><td>后端太慢</td></tr>
 *   <tr><td>其它</td><td>500</td><td>网关内部错误（看日志）</td></tr>
 * </table>
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class GatewayErrorWebExceptionHandler implements ErrorWebExceptionHandler {

    private final ObjectMapper objectMapper;

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        ServerHttpResponse response = exchange.getResponse();
        if (response.isCommitted()) {
            return Mono.error(ex);
        }

        HttpStatus status = resolveStatus(ex);
        String message = resolveMessage(status);
        String path = exchange.getRequest().getURI().getPath();
        if (status.value() >= 500) {
            log.error("网关转发失败: {} {}", exchange.getRequest().getMethod(), path, ex);
        } else {
            log.warn("网关拒绝请求: {} {} -> {} {}", exchange.getRequest().getMethod(), path,
                    status.value(), message);
        }

        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", status.value());
        body.put("msg", message);
        body.put("data", null);
        try {
            byte[] bytes = objectMapper.writeValueAsBytes(body);
            return response.writeWith(Mono.just(response.bufferFactory().wrap(bytes)));
        } catch (Exception e) {
            byte[] fallback = ("{\"code\":" + status.value() + ",\"msg\":\"" + message + "\",\"data\":null}")
                    .getBytes(StandardCharsets.UTF_8);
            return response.writeWith(Mono.just(response.bufferFactory().wrap(fallback)));
        }
    }

    private HttpStatus resolveStatus(Throwable ex) {
        Throwable cause = ex.getCause() == null ? ex : ex.getCause();
        if (ex instanceof ResponseStatusException rse) {
            HttpStatus resolved = HttpStatus.resolve(rse.getStatusCode().value());
            if (resolved != null) {
                return resolved;
            }
        }
        if (ex instanceof TimeoutException || cause instanceof TimeoutException
                || ex.getClass().getSimpleName().contains("Timeout")) {
            return HttpStatus.GATEWAY_TIMEOUT;
        }
        String name = cause.getClass().getSimpleName();
        if (name.contains("Connect") || name.contains("Unresolved") || name.contains("Unsupported")) {
            return HttpStatus.BAD_GATEWAY;
        }
        return HttpStatus.INTERNAL_SERVER_ERROR;
    }

    private String resolveMessage(HttpStatus status) {
        return switch (status) {
            case BAD_GATEWAY -> "后端服务暂时不可用，请稍后再试";
            case GATEWAY_TIMEOUT -> "后端服务响应超时，请稍后再试";
            case NOT_FOUND -> "请求的地址不存在";
            default -> "网关处理请求失败，请稍后再试";
        };
    }
}
