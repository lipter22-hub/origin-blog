package org.example.cmsuser.common.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.example.cmscommon.web.security.UserPrincipal;
import org.example.cmsuser.common.annotation.Log;
import org.example.cmsuser.modules.log.service.LogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.time.LocalDateTime;

/**
 * 操作日志切面（阶段 4.4-D：从主站迁移到 user-service）。
 *
 * <p>用户域管理接口（用户/菜单/部门）切到 user-service 后，主站的 LogAspect 切不到这些控制器；
 * 因此切面跟着"日志归属方"一起迁到本服务，直接写本地 cms_log（不需要 Feign）。</p>
 *
 * <p>日志保存是旁路能力：切面必须吞掉异常，不能影响业务方法返回。</p>
 */
@Slf4j
@Aspect
@Component
public class LogAspect {

    private static final ObjectMapper JSON = new ObjectMapper().registerModule(new JavaTimeModule());

    @Autowired
    private LogService logService;

    /** 切入点：所有带 @Log 注解的方法 */
    @Pointcut("@annotation(org.example.cmsuser.common.annotation.Log)")
    public void logPointcut() {
    }

    /**
     * 环绕通知：记录方法耗时和日志
     *
     * @param joinPoint 连接点
     * @return 业务方法返回值
     * @throws Throwable 业务异常原样抛出
     */
    @Around("logPointcut()")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        long startTime = System.currentTimeMillis();
        try {
            return joinPoint.proceed();
        } finally {
            saveLog(joinPoint, System.currentTimeMillis() - startTime);
        }
    }

    /**
     * 异步保存日志（异常吞掉，不影响业务）
     *
     * @param joinPoint 连接点
     * @param costTime  耗时（毫秒）
     */
    private void saveLog(ProceedingJoinPoint joinPoint, long costTime) {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal user)) {
                return;
            }
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes == null) {
                return;
            }
            HttpServletRequest request = attributes.getRequest();

            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            org.example.cmsuser.common.annotation.Log logAnnotation = method.getAnnotation(org.example.cmsuser.common.annotation.Log.class);
            if (logAnnotation == null) {
                return;
            }

            org.example.cmsuser.modules.log.entity.Log logEntity = new org.example.cmsuser.modules.log.entity.Log();
            logEntity.setUserId(user.getId());
            logEntity.setUsername(user.getUsername());
            logEntity.setModule(logAnnotation.module());
            logEntity.setOperation(logAnnotation.value());
            logEntity.setMethod(request.getMethod() + " " + request.getRequestURI());
            logEntity.setIp(getIpAddress(request));
            logEntity.setCostTime((int) costTime);
            logEntity.setCreateTime(LocalDateTime.now());

            Object[] args = joinPoint.getArgs();
            if (args != null && args.length > 0) {
                String params = JSON.writeValueAsString(args);
                if (params.length() > 2000) {
                    params = params.substring(0, 2000) + "...";
                }
                logEntity.setParams(params);
            }

            logService.saveAsync(logEntity);
        } catch (Exception e) {
            log.error("保存操作日志失败", e);
        }
    }

    /**
     * 获取客户端 IP（兼容网关/代理）
     *
     * @param request HTTP 请求
     * @return 客户端 IP
     */
    private String getIpAddress(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        return ip;
    }
}
