package com.mentorx.api.common.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;

/**
 * Redis configuration for caching personalized feed items
 * Provides Redis connection, cache manager, and serialization configuration
 * 
 * This configuration is only active when the "redis" profile is enabled.
 * To enable: add "redis" to spring.profiles.active in application.yml
 * or run with: ./mvnw spring-boot:run -Dspring-boot.run.profiles=redis
 * 
 * @author MentorX Development Team
 * @since 2.2.0
 */
@Configuration
@EnableCaching
@Profile("redis")
public class RedisConfig {

    @Value("${spring.data.redis.host:localhost}")
    private String redisHost;

    @Value("${spring.data.redis.port:6379}")
    private int redisPort;

    @Value("${spring.data.redis.password:}")
    private String redisPassword;

    @Value("${spring.data.redis.database:0}")
    private int redisDatabase;

    @Value("${spring.data.redis.ssl.enabled:false}")
    private boolean redisSslEnabled;
    /**
     * Configure Redis connection factory
     */
    @Bean
    public LettuceConnectionFactory redisConnectionFactory() {
        RedisStandaloneConfiguration config = new RedisStandaloneConfiguration();
        config.setHostName(redisHost);
        config.setPort(redisPort);
        config.setDatabase(redisDatabase);
        
        if (redisPassword != null && !redisPassword.isEmpty()) {
            config.setPassword(redisPassword);
        }
        
        LettuceClientConfiguration.LettuceClientConfigurationBuilder clientConfig =
            LettuceClientConfiguration.builder();

        if (redisSslEnabled) {
            clientConfig.useSsl();
        }

        return new LettuceConnectionFactory(config, clientConfig.build());
    }

    /**
     * Configure ObjectMapper for Redis JSON serialization.
     * Uses DefaultTyping to preserve type information in Redis values.
     * NOT exposed as a primary bean to avoid polluting Spring MVC / springdoc serialization.
     */
    private ObjectMapper createRedisObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.activateDefaultTyping(
            mapper.getPolymorphicTypeValidator(),
            ObjectMapper.DefaultTyping.NON_FINAL
        );
        return mapper;
    }

    /**
     * Configure RedisTemplate for generic Redis operations
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(
            RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        
        // Use String serializer for keys
        StringRedisSerializer stringSerializer = new StringRedisSerializer();
        template.setKeySerializer(stringSerializer);
        template.setHashKeySerializer(stringSerializer);
        
        // Use JSON serializer for values
        GenericJackson2JsonRedisSerializer jsonSerializer = 
            new GenericJackson2JsonRedisSerializer(createRedisObjectMapper());
        template.setValueSerializer(jsonSerializer);
        template.setHashValueSerializer(jsonSerializer);
        
        template.afterPropertiesSet();
        return template;
    }

    /**
     * Configure Cache Manager with per-cache TTL overrides.
     * Default: 1 hour. Selected caches use tighter TTLs from {@link CacheProperties}.
     */
    @Bean
    public CacheManager cacheManager(
            RedisConnectionFactory connectionFactory,
            CacheProperties cacheProperties) {

        GenericJackson2JsonRedisSerializer jsonSerializer =
            new GenericJackson2JsonRedisSerializer(createRedisObjectMapper());
        
        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(Duration.ofHours(1))
            .serializeKeysWith(
                RedisSerializationContext.SerializationPair.fromSerializer(
                    new StringRedisSerializer()
                )
            )
            .serializeValuesWith(
                RedisSerializationContext.SerializationPair.fromSerializer(jsonSerializer)
            )
            .disableCachingNullValues();

        // M12.2 H2.6 (L4 fix): per-cache TTL overrides
        java.util.Map<String, RedisCacheConfiguration> perCache = java.util.Map.of(
                CacheNames.ACTIVE_CATEGORIES, defaultConfig.entryTtl(cacheProperties.getActiveCategoriesTtl()),
                CacheNames.ACTIVE_SKILLS, defaultConfig.entryTtl(cacheProperties.getActiveSkillsTtl()),
                CacheNames.FEATURED_MENTORS, defaultConfig.entryTtl(cacheProperties.getFeaturedMentorsTtl()),
                CacheNames.DASHBOARD, defaultConfig.entryTtl(cacheProperties.getDashboardTtl()),
                CacheNames.ANALYTICS, defaultConfig.entryTtl(cacheProperties.getAnalyticsTtl()),
                CacheNames.PUBLIC_MENTOR_PROFILE, defaultConfig.entryTtl(cacheProperties.getPublicMentorProfileTtl()),
                CacheNames.MENTOR_RATING_SUMMARY, defaultConfig.entryTtl(cacheProperties.getMentorRatingSummaryTtl()),
                CacheNames.PLATFORM_SETTINGS, defaultConfig.entryTtl(cacheProperties.getPlatformSettingsTtl())
        );

        return RedisCacheManager.builder(connectionFactory)
            .cacheDefaults(defaultConfig)
            .withInitialCacheConfigurations(perCache)
            .transactionAware()
            .build();
    }

    /**
     * Configure Bucket4j ProxyManager for distributed rate limiting
     */
    @Bean
    public io.github.bucket4j.distributed.proxy.ProxyManager<String> proxyManager(LettuceConnectionFactory connectionFactory) {
        Object nativeClient = connectionFactory.getNativeClient();
        if (nativeClient instanceof io.lettuce.core.RedisClient client) {
            io.lettuce.core.api.StatefulRedisConnection<String, byte[]> connection = 
                client.connect(io.lettuce.core.codec.RedisCodec.of(
                    io.lettuce.core.codec.StringCodec.UTF8, 
                    io.lettuce.core.codec.ByteArrayCodec.INSTANCE));
                    
            return io.github.bucket4j.redis.lettuce.cas.LettuceBasedProxyManager.builderFor(connection)
                .withExpirationStrategy(io.github.bucket4j.distributed.ExpirationAfterWriteStrategy.basedOnTimeForRefillingBucketUpToMax(Duration.ofSeconds(10)))
                .build();
        }
        throw new IllegalStateException("Unsupported Redis client: " + nativeClient.getClass());
    }
}
