package com.exam.aspect;

import com.exam.entity.OperationLog;
import com.exam.mapper.OperationLogMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;

/**
 * 操作日志 AOP 切面
 * 拦截所有带 @OperationLog 注解的 Controller 方法，自动记录操作日志
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperationLogAspect {

    private final OperationLogMapper operationLogMapper;
    private final ObjectMapper objectMapper;

    @Pointcut("@annotation(com.exam.annotation.OperationLog)")
    public void operationLogPointcut() {}

    @Around("operationLogPointcut()")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        long startTime = System.currentTimeMillis();
        OperationLog logEntity = new OperationLog();

        try {
            // 获取注解信息
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            com.exam.annotation.OperationLog annotation =
                    method.getAnnotation(com.exam.annotation.OperationLog.class);

            logEntity.setModule(annotation.module());
            logEntity.setOperation(annotation.operation());
            logEntity.setMethod(method.getDeclaringClass().getSimpleName() + "." + method.getName());

            // 获取请求信息
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                logEntity.setRequestUri(request.getRequestURI());
                logEntity.setRequestMethod(request.getMethod());
                logEntity.setIp(getClientIp(request));

                // 获取当前用户信息（从 JWT 拦截器设置的 request attribute）
                Object userId = request.getAttribute("userId");
                Object username = request.getAttribute("username");
                Object role = request.getAttribute("role");

                if (userId != null) logEntity.setUserId(Long.valueOf(userId.toString()));
                if (username != null) logEntity.setUsername(username.toString());
                if (role != null) logEntity.setRole(role.toString());
            }

            // 记录请求参数（脱敏处理）
            Object[] args = joinPoint.getArgs();
            try {
                // 过滤 HttpServletRequest/Response 等不可序列化参数
                Object[] filteredArgs = new Object[args.length];
                for (int i = 0; i < args.length; i++) {
                    if (args[i] instanceof HttpServletRequest ||
                        args[i] instanceof javax.servlet.http.HttpServletResponse) {
                        filteredArgs[i] = "[request/response]";
                    } else {
                        filteredArgs[i] = args[i];
                    }
                }
                logEntity.setParams(objectMapper.writeValueAsString(filteredArgs));
            } catch (Exception e) {
                logEntity.setParams("参数序列化失败");
            }

            // 执行目标方法
            Object result = joinPoint.proceed();

            // 记录成功
            logEntity.setCostTime(System.currentTimeMillis() - startTime);
            logEntity.setResultCode(200);

            return result;

        } catch (Throwable e) {
            // 记录失败
            logEntity.setCostTime(System.currentTimeMillis() - startTime);
            logEntity.setResultCode(500);
            logEntity.setErrorMsg(e.getMessage() != null ?
                    e.getMessage().substring(0, Math.min(e.getMessage().length(), 500)) : "未知错误");
            throw e;

        } finally {
            // 异步记录日志（不阻塞主线程）
            try {
                operationLogMapper.insert(logEntity);
            } catch (Exception e) {
                log.error("操作日志写入失败", e);
            }
        }
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }
}
