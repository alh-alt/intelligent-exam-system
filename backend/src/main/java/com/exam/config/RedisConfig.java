package com.exam.config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

/**
 * 缓存配置
 *
 * - Redis 可用 → RedisCacheManager（生产级）
 * - Redis 不可用 → ConcurrentMapCacheManager（开发内存缓存兜底）
 */
@Slf4j
@Configuration
@EnableCaching
public class RedisConfig {

    /**
     * Redis 缓存管理器（仅当 RedisConnectionFactory Bean 存在时创建）
     */
    @Bean
    @Primary
    @ConditionalOnBean(RedisConnectionFactory.class)
    CacheManager redisCacheManager(RedisConnectionFactory factory) {
        log.info("✅ Redis 缓存管理器已启用");

        Jackson2JsonRedisSerializer<Object> jacksonSerializer = new Jackson2JsonRedisSerializer<>(Object.class);
        ObjectMapper mapper = new ObjectMapper();
        mapper.setVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY);
        mapper.activateDefaultTyping(LaissezFaireSubTypeValidator.instance, ObjectMapper.DefaultTyping.NON_FINAL);
        jacksonSerializer.setObjectMapper(mapper);

        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(30))
                .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(jacksonSerializer))
                .disableCachingNullValues();

        Map<String, RedisCacheConfiguration> configMap = new HashMap<>();
        configMap.put("questionStats", defaultConfig.entryTtl(Duration.ofHours(1)));
        configMap.put("papers", defaultConfig.entryTtl(Duration.ofMinutes(10)));
        configMap.put("tokenBlacklist", defaultConfig.entryTtl(Duration.ofHours(24)));

        return RedisCacheManager.builder(factory)
                .cacheDefaults(defaultConfig)
                .withInitialCacheConfigurations(configMap)
                .build();
    }

    /**
     * 内存缓存兜底（Redis 不可用时自动启用）
     */
    @Bean
    @ConditionalOnMissingBean(CacheManager.class)
    CacheManager fallbackCacheManager() {
        log.warn("⚠️ Redis 不可用，使用内存缓存（重启后丢失，仅适用开发/测试）");
        return new ConcurrentMapCacheManager("questionStats", "papers", "tokenBlacklist");
    }
}
