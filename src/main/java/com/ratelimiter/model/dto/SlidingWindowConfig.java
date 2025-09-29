package com.ratelimiter.model.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * Configuration for Sliding Window rate limiter.
 * Provides more accurate rate limiting by using multiple segments within a window.
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
public class SlidingWindowConfig extends RateLimitConfig {
    private static final int DEFAULT_SEGMENTS = 10;
    
    private long windowSizeSeconds;
    private int segments;
    
    public SlidingWindowConfig(String userId, int capacity, long windowSizeSeconds, int segments) {
        super(userId, RateLimitType.SLIDING_WINDOW, capacity);
        this.windowSizeSeconds = windowSizeSeconds;
        this.segments = segments;
    }
    
    public SlidingWindowConfig(String userId, int capacity, long windowSizeSeconds) {
        this(userId, capacity, windowSizeSeconds, DEFAULT_SEGMENTS);
    }
}
