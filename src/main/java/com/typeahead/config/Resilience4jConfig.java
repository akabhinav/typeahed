package com.typeahead.config;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Resilience4j configuration for fault tolerance and rate limiting.
 *
 * This configuration provides:
 * - Circuit breaker for preventing cascade failures
 * - Rate limiting to prevent system overload
 * - Automatic fallback mechanisms
 *
 * Circuit Breaker:
 * - Protects the system from repeated failures
 * - Opens when failure rate exceeds threshold
 * - Allows recovery time before retrying
 *
 * Rate Limiter:
 * - Limits requests per user/IP to prevent abuse
 * - Ensures fair resource allocation
 * - Protects against DoS attacks
 *
 * @author Typeahead Team
 * @version 1.0.0
 */
@Slf4j
@Configuration
public class Resilience4jConfig {

    /**
     * Configures circuit breaker registry.
     *
     * Circuit breaker configuration:
     * - Failure rate threshold: 50%
     * - Wait duration in open state: 60 seconds
     * - Sliding window size: 100 calls
     * - Minimum number of calls: 10
     *
     * @return CircuitBreakerRegistry
     */
    @Bean
    public CircuitBreakerRegistry circuitBreakerRegistry() {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
            .failureRateThreshold(50.0f) // Open circuit when 50% of calls fail
            .waitDurationInOpenState(Duration.ofSeconds(60)) // Wait 60s before half-open
            .slidingWindowSize(100) // Track last 100 calls
            .minimumNumberOfCalls(10) // Need at least 10 calls before calculating rate
            .permittedNumberOfCallsInHalfOpenState(5) // Allow 5 test calls in half-open
            .automaticTransitionFromOpenToHalfOpenEnabled(true)
            .build();

        CircuitBreakerRegistry registry = CircuitBreakerRegistry.of(config);

        log.info("Circuit breaker registry configured with failure threshold: 50%");

        return registry;
    }

    /**
     * Configures rate limiter registry.
     *
     * Rate limiter configuration:
     * - Limit: 100 requests per second per user
     * - Timeout: 500ms wait time for permission
     *
     * This prevents abuse and ensures fair resource allocation.
     *
     * @return RateLimiterRegistry
     */
    @Bean
    public RateLimiterRegistry rateLimiterRegistry() {
        RateLimiterConfig config = RateLimiterConfig.custom()
            .limitForPeriod(100) // 100 requests
            .limitRefreshPeriod(Duration.ofSeconds(1)) // per second
            .timeoutDuration(Duration.ofMillis(500)) // Wait up to 500ms for permission
            .build();

        RateLimiterRegistry registry = RateLimiterRegistry.of(config);

        log.info("Rate limiter registry configured: 100 requests/second");

        return registry;
    }
}
