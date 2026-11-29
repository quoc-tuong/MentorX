package com.mentorx.api.common.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.cache.CaffeineCacheMetrics;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.cache.transaction.TransactionAwareCacheManagerProxy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.time.Duration;
import java.util.List;

@Configuration
@EnableCaching
@Profile("!redis")
public class LocalCacheConfig {

    @Bean
    public CacheManager cacheManager(CacheProperties properties, MeterRegistry meterRegistry) {
        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(List.of(
                cache(CacheNames.ACTIVE_CATEGORIES, properties.getActiveCategoriesTtl(), properties, meterRegistry),
                cache(CacheNames.ACTIVE_SKILLS, properties.getActiveSkillsTtl(), properties, meterRegistry),
                cache(CacheNames.FEATURED_MENTORS, properties.getFeaturedMentorsTtl(), properties, meterRegistry),
                cache(CacheNames.DASHBOARD, properties.getDashboardTtl(), properties, meterRegistry),
                cache(CacheNames.ANALYTICS, properties.getAnalyticsTtl(), properties, meterRegistry),
                cache(CacheNames.PUBLIC_MENTOR_PROFILE, properties.getPublicMentorProfileTtl(), properties, meterRegistry),
                cache(CacheNames.MENTOR_RATING_SUMMARY, properties.getMentorRatingSummaryTtl(), properties, meterRegistry),
                cache(CacheNames.PLATFORM_SETTINGS, properties.getPlatformSettingsTtl(), properties, meterRegistry)
        ));
        manager.initializeCaches();
        return new TransactionAwareCacheManagerProxy(manager);
    }

    private Cache cache(String name, Duration ttl, CacheProperties properties, MeterRegistry meterRegistry) {
        var nativeCache = Caffeine.newBuilder()
                .maximumSize(properties.getMaximumSize())
                .expireAfterWrite(ttl)
                .recordStats()
                .build();
        CaffeineCache springCache = new CaffeineCache(name, nativeCache, false);
        CaffeineCacheMetrics.monitor(meterRegistry, nativeCache, name);
        return springCache;
    }
}
