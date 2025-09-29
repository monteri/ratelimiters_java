package com.ratelimiter.service;

import com.ratelimiter.constants.AppConstants;
import com.ratelimiter.model.dto.RateLimitConfig;
import com.ratelimiter.model.dto.RateLimitStats;
import com.ratelimiter.ratelimiter.RateLimiter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Service that manages different rate limiter implementations.
 * Uses a strategy pattern to delegate to appropriate rate limiter based on type.
 */
@Service
@Slf4j
public class RateLimiterService {
    
    private final Map<RateLimitConfig.RateLimitType, RateLimiter> rateLimiters;
    
    @Autowired
    public RateLimiterService(List<RateLimiter> rateLimiterImplementations) {
        this.rateLimiters = rateLimiterImplementations.stream()
            .collect(Collectors.toMap(
                RateLimiter::getSupportedType,
                Function.identity()
            ));
        
        log.info("Initialized RateLimiterService with {} rate limiter implementations: {}", 
                rateLimiters.size(), rateLimiters.keySet());
    }
    
    /**
     * Check if a request should be allowed based on the rate limit configuration.
     * 
     * @param config The rate limit configuration
     * @return RateLimitStats containing the result and current state
     */
    public RateLimitStats checkRateLimit(RateLimitConfig config) {
        RateLimiter rateLimiter = getRateLimiter(config.getType());
        return rateLimiter.checkRateLimit(config);
    }
    
    /**
     * Get current rate limit statistics for a user based on configuration.
     * 
     * @param config The rate limit configuration
     * @return RateLimitStats containing current state
     */
    public RateLimitStats getStats(RateLimitConfig config) {
        RateLimiter rateLimiter = getRateLimiter(config.getType());
        return rateLimiter.getStats(config);
    }
    
    /**
     * Get the appropriate rate limiter for the given type.
     * 
     * @param type The rate limit type
     * @return The rate limiter implementation
     * @throws IllegalArgumentException if no rate limiter is found for the type
     */
    private RateLimiter getRateLimiter(RateLimitConfig.RateLimitType type) {
        RateLimiter rateLimiter = rateLimiters.get(type);
        if (rateLimiter == null) {
            throw new IllegalArgumentException(AppConstants.NO_RATE_LIMITER_FOUND + ": " + type);
        }
        return rateLimiter;
    }
}
