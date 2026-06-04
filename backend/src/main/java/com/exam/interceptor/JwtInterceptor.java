package com.exam.interceptor;

import com.exam.common.Constants;
import com.exam.service.TokenService;
import com.exam.util.JwtUtil;
import io.jsonwebtoken.Claims;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * JWT认证拦截器（含 Token 黑名单检查）
 */
@Slf4j
@Component
public class JwtInterceptor implements HandlerInterceptor {

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired(required = false)
    private TokenService tokenService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String token = request.getHeader(Constants.TOKEN_HEADER);
        if (StringUtils.hasText(token) && token.startsWith(Constants.TOKEN_PREFIX)) {
            token = token.substring(Constants.TOKEN_PREFIX.length());
        }

        if (!StringUtils.hasText(token)) {
            write401(response, "未登录，请先登录");
            return false;
        }

        try {
            // 检查 Token 黑名单（Redis 不可用时跳过）
            if (tokenService != null && tokenService.isBlacklisted(token)) {
                write401(response, "Token已失效，请重新登录");
                return false;
            }

            Claims claims = jwtUtil.parseToken(token);
            if (claims == null) {
                write401(response, "Token无效或已过期");
                return false;
            }

            request.setAttribute("userId", Long.valueOf(claims.get("userId").toString()));
            request.setAttribute("username", claims.get("username", String.class));
            request.setAttribute("role", claims.get("role", String.class));
            return true;
        } catch (Exception e) {
            log.error("Token解析失败", e);
            write401(response, "Token无效或已过期");
            return false;
        }
    }

    private void write401(HttpServletResponse response, String message) throws Exception {
        response.setStatus(401);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":401,\"message\":\"" + message + "\"}");
    }
}
