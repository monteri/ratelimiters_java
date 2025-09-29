package com.ratelimiter.ratelimiter;

import com.ratelimiter.model.dto.RateLimitConfig;
import com.ratelimiter.model.dto.RateLimitStats;

/**
 * Interface for rate limiting implementations.
 * Provides a common contract for different rate limiting algorithms.
 */
public interface RateLimiter {
    
    /**
     * Check if a request should be allowed based on the rate limit configuration.
     * 
     * @param config The rate limit configuration
     * @return RateLimitStats containing the result and current state
     */
    RateLimitStats checkRateLimit(RateLimitConfig config);
    
    /**
     * Get current rate limit statistics for a user based on configuration.
     * 
     * @param config The rate limit configuration
     * @return RateLimitStats containing current state
     */
    RateLimitStats getStats(RateLimitConfig config);
    
    /**
     * Get the type of rate limiter this implementation handles.
     * 
     * @return The rate limit type
     */
    RateLimitConfig.RateLimitType getSupportedType();
}
