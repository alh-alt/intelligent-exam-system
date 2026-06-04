package com.exam.security;

import com.exam.common.Constants;
import com.exam.service.TokenService;
import com.exam.util.JwtUtil;
import io.jsonwebtoken.Claims;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Collections;

/**
 * JWT 认证过滤器（Spring Security 集成）
 *
 * 替代原有 JwtInterceptor，集成到 Spring Security 过滤器链中，
 * 使 @PreAuthorize 能获取当前用户角色。
 */
@Slf4j
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired(required = false)
    private TokenService tokenService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String token = extractToken(request);

        if (StringUtils.hasText(token)) {
            try {
                // 检查黑名单（Redis 不可用时跳过）
                if (tokenService != null && tokenService.isBlacklisted(token)) {
                    chain.doFilter(request, response);
                    return;
                }

                Claims claims = jwtUtil.parseToken(token);
                if (claims != null) {
                    String role = claims.get("role", String.class);
                    String username = claims.get("username", String.class);
                    Long userId = Long.valueOf(claims.get("userId").toString());

                    // 构建 Spring Security 认证对象
                    SimpleGrantedAuthority authority = new SimpleGrantedAuthority(
                            "ROLE_" + (role != null ? role : "STUDENT"));
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(
                                    new JwtUserDetails(userId, username, role),
                                    null,
                                    Collections.singletonList(authority));
                    SecurityContextHolder.getContext().setAuthentication(authentication);

                    // 同时存入 request attribute（兼容旧代码）
                    request.setAttribute("userId", userId);
                    request.setAttribute("username", username);
                    request.setAttribute("role", role);
                }
            } catch (Exception e) {
                log.debug("JWT 解析失败: {}", e.getMessage());
                SecurityContextHolder.clearContext();
            }
        }

        chain.doFilter(request, response);
    }

    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader(Constants.TOKEN_HEADER);
        if (StringUtils.hasText(header) && header.startsWith(Constants.TOKEN_PREFIX)) {
            return header.substring(Constants.TOKEN_PREFIX.length());
        }
        return null;
    }
}
