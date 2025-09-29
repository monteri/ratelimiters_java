package com.ratelimiter.model.response;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RateLimitStatsResponse {
    private String userId;
    private long remainingTokens;
    private long availableTokens;
    private long nextRefillTime;
    private long currentTime;
    private boolean allowed;
    private String message;
}
