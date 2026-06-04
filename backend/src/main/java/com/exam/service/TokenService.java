package com.exam.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * Token 黑名单服务（依赖 Redis）
 *
 * 仅在 Redis 可用时生效。
 * Redis 不可用时（开发环境），黑名单功能自动降级——Token 不会主动失效，
 * 但 JWT 签名校验和过期时间仍然有效。
 */
@Slf4j
@Service
@ConditionalOnBean(StringRedisTemplate.class)
public class TokenService {

    private static final String BLACKLIST_PREFIX = "token:blacklist:";
    private static final String BLACKLIST_VALUE = "1";

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 将 Token 加入黑名单
     */
    public void blacklist(String token, long expirationMillis) {
        if (expirationMillis <= 0) return;
        try {
            String key = BLACKLIST_PREFIX + token;
            stringRedisTemplate.opsForValue().set(key, BLACKLIST_VALUE, expirationMillis, TimeUnit.MILLISECONDS);
            log.debug("Token 已加入黑名单");
        } catch (Exception e) {
            log.warn("Token 黑名单写入失败（Redis 可能不可用）: {}", e.getMessage());
        }
    }

    /**
     * 检查 Token 是否在黑名单中
     */
    public boolean isBlacklisted(String token) {
        try {
            String key = BLACKLIST_PREFIX + token;
            return Boolean.TRUE.equals(stringRedisTemplate.hasKey(key));
        } catch (Exception e) {
            log.warn("Token 黑名单检查失败（Redis 可能不可用）: {}", e.getMessage());
            return false; // Redis 不可用时，不拦截任何 Token
        }
    }
}
