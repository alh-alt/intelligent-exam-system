package com.exam.config;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Resilience4j 熔断配置
 *
 * 用于保护 DeepSeek AI 调用：
 * - 50% 失败率自动熔断
 * - 30 秒后尝试半开恢复
 * - 最多 5 次半开调用确认恢复
 */
@Configuration
public class Resilience4jConfig {

    @Bean
    public CircuitBreakerRegistry circuitBreakerRegistry() {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                // 滑动窗口大小（最近 N 次调用）
                .slidingWindowSize(10)
                // 滑动窗口类型（基于次数）
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                // 失败率阈值（超过 50% 触发熔断）
                .failureRateThreshold(50)
                // 熔断后等待时间（30 秒后进入半开状态）
                .waitDurationInOpenState(Duration.ofSeconds(30))
                // 半开状态允许的调用次数
                .permittedNumberOfCallsInHalfOpenState(5)
                // 慢调用阈值（5 秒）
                .slowCallDurationThreshold(Duration.ofSeconds(5))
                // 慢调用率阈值（超过 50% 也触发熔断）
                .slowCallRateThreshold(50)
                // 最少调用次数（窗口内少于 5 次不触发熔断）
                .minimumNumberOfCalls(5)
                .build();

        return CircuitBreakerRegistry.of(config);
    }
}
