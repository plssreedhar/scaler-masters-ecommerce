package com.scaler.ecom.product.config;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.scaler.ecom.product.dto.CategoryResponse;
import com.scaler.ecom.product.dto.ProductResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.cache.RedisCacheManagerBuilderCustomizer;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;
import java.util.List;

/**
 * Redis cache-aside for catalog reads.
 *  - "products":   ProductResponse by id, TTL 10 min, evicted on update/delete
 *  - "categories": full category list, TTL 1 h, evicted on create
 * Values are JSON (readable in redis-cli). If Redis is down, cache errors are logged and the
 * request falls through to MySQL instead of failing.
 */
@Configuration
@EnableCaching
public class CacheConfig implements CachingConfigurer {

    public static final String PRODUCTS = "products";
    public static final String CATEGORIES = "categories";

    private static final Logger log = LoggerFactory.getLogger(CacheConfig.class);

    @Bean
    RedisCacheManagerBuilderCustomizer redisCacheCustomizer(ObjectMapper objectMapper,
                                                            @Value("${app.cache.product-ttl}") Duration productTtl,
                                                            @Value("${app.cache.category-ttl}") Duration categoryTtl) {
        ObjectMapper mapper = objectMapper.copy();
        JavaType categoryList = mapper.getTypeFactory().constructCollectionType(List.class, CategoryResponse.class);
        return builder -> builder
                .withCacheConfiguration(PRODUCTS, base(productTtl)
                        .serializeValuesWith(SerializationPair.fromSerializer(
                                new Jackson2JsonRedisSerializer<>(mapper, ProductResponse.class))))
                .withCacheConfiguration(CATEGORIES, base(categoryTtl)
                        .serializeValuesWith(SerializationPair.fromSerializer(
                                new Jackson2JsonRedisSerializer<>(mapper, categoryList))));
    }

    private static RedisCacheConfiguration base(Duration ttl) {
        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(ttl)
                .disableCachingNullValues()
                .prefixCacheNameWith("product-service:")
                .serializeKeysWith(SerializationPair.fromSerializer(new StringRedisSerializer()));
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            @Override
            public void handleCacheGetError(RuntimeException e, Cache cache, Object key) {
                log.warn("Cache GET failed cache={} key={}: {}", cache.getName(), key, e.getMessage());
            }

            @Override
            public void handleCachePutError(RuntimeException e, Cache cache, Object key, Object value) {
                log.warn("Cache PUT failed cache={} key={}: {}", cache.getName(), key, e.getMessage());
            }

            @Override
            public void handleCacheEvictError(RuntimeException e, Cache cache, Object key) {
                log.warn("Cache EVICT failed cache={} key={}: {}", cache.getName(), key, e.getMessage());
            }

            @Override
            public void handleCacheClearError(RuntimeException e, Cache cache) {
                log.warn("Cache CLEAR failed cache={}: {}", cache.getName(), e.getMessage());
            }
        };
    }
}
