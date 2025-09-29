package com.ratelimiter.model.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * Configuration for Fixed Window rate limiter.
 * Allows a fixed number of requests per time window.
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
public class FixedWindowConfig extends RateLimitConfig {
    private long windowSizeSeconds;
    
    public FixedWindowConfig(String userId, int capacity, long windowSizeSeconds) {
        super(userId, RateLimitType.FIXED_WINDOW, capacity);
        this.windowSizeSeconds = windowSizeSeconds;
    }
}
