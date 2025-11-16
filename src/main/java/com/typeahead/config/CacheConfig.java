package com.typeahead.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.util.concurrent.TimeUnit;

/**
 * Local cache configuration using Caffeine.
 *
 * This provides a two-level caching strategy:
 * - L1: Local in-memory cache (Caffeine) - very fast, per-instance
 * - L2: Distributed cache (Redis) - shared across instances
 *
 * Caffeine is used for:
 * - Ultra-low latency access (microseconds)
 * - Reducing load on Redis
 * - Caching hot data locally
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Slf4j
@Configuration
@EnableCaching
public class CacheConfig {

    /**
     * Creates local Caffeine cache manager for L1 caching.
     *
     * Cache configuration:
     * - Maximum size: 10,000 entries
     * - TTL: 30 minutes
     * - Eviction policy: LRU (Least Recently Used)
     *
     * @return CacheManager
     */
    @Bean
    @Primary
    public CacheManager caffeineCacheManager() {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager("localCache");

        cacheManager.setCaffeine(Caffeine.newBuilder()
            .maximumSize(10_000) // Max 10,000 entries
            .expireAfterWrite(30, TimeUnit.MINUTES) // 30 min TTL
            .expireAfterAccess(15, TimeUnit.MINUTES) // 15 min idle timeout
            .recordStats() // Enable statistics
        );

        log.info("Caffeine cache manager configured with max size: 10,000");

        return cacheManager;
    }
}
