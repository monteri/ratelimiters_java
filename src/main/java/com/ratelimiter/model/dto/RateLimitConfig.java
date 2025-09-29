package com.ratelimiter.model.dto;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Abstract base class for rate limit configurations.
 * Each rate limiter type should extend this class with its specific parameters.
 */
@Data
@NoArgsConstructor
@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.PROPERTY,
    property = "type"
)
@JsonSubTypes({
    @JsonSubTypes.Type(value = TokenBucketConfig.class, name = "TOKEN_BUCKET"),
    @JsonSubTypes.Type(value = FixedWindowConfig.class, name = "FIXED_WINDOW"),
    @JsonSubTypes.Type(value = SlidingWindowConfig.class, name = "SLIDING_WINDOW")
})
public abstract class RateLimitConfig {
    protected String userId;
    protected RateLimitType type;
    protected int capacity;
    
    public RateLimitConfig(String userId, RateLimitType type, int capacity) {
        this.userId = userId;
        this.type = type;
        this.capacity = capacity;
    }
    
    public enum RateLimitType {
        TOKEN_BUCKET,
        FIXED_WINDOW,
        SLIDING_WINDOW
    }
    
    public enum RefillMode {
        GREEDY,
        INTERVALLY
    }
}
