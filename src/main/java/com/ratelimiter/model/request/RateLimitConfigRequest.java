package com.ratelimiter.model.request;

import com.ratelimiter.model.dto.RateLimitConfig;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RateLimitConfigRequest {
    private String userId;
    private RateLimitConfig.RateLimitType type;
    private int capacity;
    private int refillTokens;
    private long refillPeriodSeconds;
    private RateLimitConfig.RefillMode refillMode;
    private long windowSizeSeconds;
    private int segments;
}
