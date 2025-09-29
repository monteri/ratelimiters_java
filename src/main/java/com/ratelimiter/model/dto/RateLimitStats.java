package com.ratelimiter.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RateLimitStats {
    private String userId;
    private long remainingTokens;
    private long availableTokens;
    private long nextRefillTime;
    private long currentTime;
    private boolean allowed;
    private String message;
}
