package com.bhc.bootfeet.config;

import com.bhc.bootfeet.dto.EventDto;
import com.bhc.bootfeet.dto.VenueDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;

import java.time.Duration;
import java.util.List;

@Configuration
@EnableCaching
public class CacheConfig implements CachingConfigurer {

    private static final Logger log = LoggerFactory.getLogger(CacheConfig.class);

    public static final String CACHE_PUBLIC_EVENTS = "publicEvents-v22";
    public static final String CACHE_PUBLIC_SCHEDULE = "publicSchedule-v22";
    public static final String CACHE_VENUES = "venues-v22";

    @Bean
    @ConditionalOnProperty(name = "spring.cache.type", havingValue = "redis")
    public RedisCacheManager redisCacheManager(RedisConnectionFactory connectionFactory) {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return RedisCacheManager.builder(connectionFactory)
                .withCacheConfiguration(CACHE_PUBLIC_EVENTS, listCache(mapper, EventDto.EventView.class, 2))
                .withCacheConfiguration(CACHE_PUBLIC_SCHEDULE, listCache(mapper, EventDto.ScheduleItemView.class, 2))
                .withCacheConfiguration(CACHE_VENUES, listCache(mapper, VenueDto.VenueResponse.class, 5))
                .disableCreateOnMissingCache()
                .transactionAware()
                .build();
    }

    private RedisCacheConfiguration listCache(ObjectMapper mapper, Class<?> itemType, int minutes) {
        var type = mapper.getTypeFactory().constructCollectionType(List.class, itemType);
        var serializer = new Jackson2JsonRedisSerializer<>(mapper, type);
        return RedisCacheConfiguration.defaultCacheConfig()
                .prefixCacheNameWith("bootfete:v4:")
                .entryTtl(Duration.ofMinutes(minutes))
                .disableCachingNullValues()
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(serializer));
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return new CacheErrorHandler() {
            @Override
            public void handleCacheGetError(RuntimeException exception, Cache cache, Object key) {
                log.warn("Cache GET fallback for cache={} key={}: {}", cache.getName(), key, exception.getMessage());
            }

            @Override
            public void handleCachePutError(RuntimeException exception, Cache cache, Object key, Object value) {
                log.warn("Cache PUT skipped for cache={} key={}: {}", cache.getName(), key, exception.getMessage());
            }

            @Override
            public void handleCacheEvictError(RuntimeException exception, Cache cache, Object key) {
                log.warn("Cache EVICT skipped for cache={} key={}: {}", cache.getName(), key, exception.getMessage());
            }

            @Override
            public void handleCacheClearError(RuntimeException exception, Cache cache) {
                log.warn("Cache CLEAR skipped for cache={}: {}", cache.getName(), exception.getMessage());
            }
        };
    }
}
