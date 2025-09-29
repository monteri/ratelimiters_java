package com.ratelimiter.model.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * Configuration for Token Bucket rate limiter.
 * Supports both GREEDY (smooth) and INTERVALLY (stepwise) refill modes.
 */
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
public class TokenBucketConfig extends RateLimitConfig {
    private int refillTokens;
    private long refillPeriodSeconds;
    private RefillMode refillMode;
    
    public TokenBucketConfig(String userId, int capacity, int refillTokens, 
                           long refillPeriodSeconds, RefillMode refillMode) {
        super(userId, RateLimitType.TOKEN_BUCKET, capacity);
        this.refillTokens = refillTokens;
        this.refillPeriodSeconds = refillPeriodSeconds;
        this.refillMode = refillMode;
    }
    
    public TokenBucketConfig(String userId, int capacity, int refillTokens, long refillPeriodSeconds) {
        this(userId, capacity, refillTokens, refillPeriodSeconds, RefillMode.GREEDY);
    }
}
