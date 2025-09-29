package com.ratelimiter.ratelimiter;

import com.ratelimiter.constants.AppConstants;
import com.ratelimiter.model.dto.RateLimitConfig;
import com.ratelimiter.model.dto.RateLimitStats;
import com.ratelimiter.model.dto.TokenBucketConfig;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Token Bucket rate limiter implementation using Bucket4j.
 * Supports both GREEDY (smooth) and INTERVALLY (stepwise) refill modes.
 */
@Component
@Slf4j
public class TokenBucketRateLimiter implements RateLimiter {
    
    private static final long NANOSECONDS_PER_MILLISECOND = AppConstants.NANOSECONDS_PER_MILLISECOND;
    private static final int TOKENS_TO_CONSUME = AppConstants.TOKENS_TO_CONSUME;
    
    private final ConcurrentMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    
    @Override
    public RateLimitStats checkRateLimit(RateLimitConfig config) {
        if (config == null) {
            throw new NullPointerException("Config cannot be null");
        }
        if (!(config instanceof TokenBucketConfig)) {
            throw new IllegalArgumentException("TokenBucketRateLimiter requires TokenBucketConfig");
        }
        
        TokenBucketConfig tokenBucketConfig = (TokenBucketConfig) config;
        if (tokenBucketConfig.getType() != RateLimitConfig.RateLimitType.TOKEN_BUCKET) {
            throw new IllegalArgumentException("TokenBucketRateLimiter requires TOKEN_BUCKET type");
        }

        if (tokenBucketConfig.getCapacity() <= 0) {
            long currentTime = System.currentTimeMillis();
            return new RateLimitStats(tokenBucketConfig.getUserId(), 0, 0, currentTime, currentTime, false, "Rate limit exceeded. Capacity is zero.");
        }
        
        String bucketKey = tokenBucketConfig.getUserId() + "_" + tokenBucketConfig.getType();
        Bucket bucket = getOrCreateBucket(tokenBucketConfig, bucketKey);
        
        var probe = bucket.tryConsumeAndReturnRemaining(TOKENS_TO_CONSUME);
        
        RateLimitStats stats = generateStatsFromProbe(probe, tokenBucketConfig.getUserId(), true);
        
        log.debug("Rate limit check for user {}: allowed={}, remaining={}, nextRefill={}", 
                 tokenBucketConfig.getUserId(), probe.isConsumed(), probe.getRemainingTokens(), stats.getNextRefillTime());
        
        return stats;
    }
    
    @Override
    public RateLimitStats getStats(RateLimitConfig config) {
        if (config == null) {
            throw new NullPointerException("Config cannot be null");
        }
        if (!(config instanceof TokenBucketConfig)) {
            throw new IllegalArgumentException("TokenBucketRateLimiter requires TokenBucketConfig");
        }
        
        TokenBucketConfig tokenBucketConfig = (TokenBucketConfig) config;
        if (tokenBucketConfig.getType() != RateLimitConfig.RateLimitType.TOKEN_BUCKET) {
            throw new IllegalArgumentException("TokenBucketRateLimiter requires TOKEN_BUCKET type");
        }
        
        String bucketKey = tokenBucketConfig.getUserId() + "_" + tokenBucketConfig.getType();
        Bucket bucket = buckets.get(bucketKey);
        
        if (bucket == null) {
            long currentTime = System.currentTimeMillis();
            return new RateLimitStats(tokenBucketConfig.getUserId(), tokenBucketConfig.getCapacity(), tokenBucketConfig.getCapacity(), currentTime, currentTime, true, "Current rate limit status");
        }
        
        var probe = bucket.estimateAbilityToConsume(TOKENS_TO_CONSUME);
        
        RateLimitStats stats = generateStatsFromProbe(probe, tokenBucketConfig.getUserId(), false);
        
        return stats;
    }
    
    @Override
    public RateLimitConfig.RateLimitType getSupportedType() {
        return RateLimitConfig.RateLimitType.TOKEN_BUCKET;
    }
    
    /**
     * Generate RateLimitStats from a probe result (either ConsumptionProbe or EstimationProbe).
     * 
     * @param probe The probe result from bucket operation
     * @param userId The user identifier
     * @param isConsumptionCheck Whether this is from a consumption check (true) or stats query (false)
     * @return RateLimitStats containing the result and current state
     */
    private RateLimitStats generateStatsFromProbe(Object probe, String userId, boolean isConsumptionCheck) {
        RateLimitStats stats = new RateLimitStats();
        stats.setUserId(userId);
        stats.setCurrentTime(System.currentTimeMillis());
        
        long remainingTokens;
        long nanosToWait;
        boolean allowed;
        
        if (probe instanceof io.github.bucket4j.ConsumptionProbe consumptionProbe) {
            allowed = consumptionProbe.isConsumed();
            remainingTokens = consumptionProbe.getRemainingTokens();
            nanosToWait = consumptionProbe.getNanosToWaitForRefill();
        } else if (probe instanceof io.github.bucket4j.EstimationProbe estimationProbe) {
            remainingTokens = estimationProbe.getRemainingTokens();
            allowed = remainingTokens > 0;
            nanosToWait = estimationProbe.getNanosToWaitForRefill();
        } else {
            throw new IllegalArgumentException("Unsupported probe type: " + probe.getClass());
        }
        
        stats.setAllowed(allowed);
        stats.setRemainingTokens(remainingTokens);
        stats.setAvailableTokens(remainingTokens);

        if (nanosToWait > 0) {
            stats.setNextRefillTime(System.currentTimeMillis() + (nanosToWait / NANOSECONDS_PER_MILLISECOND));
        } else {
            // When tokens are available, next refill time is not applicable
            // Set to 0 to indicate "no refill needed" or "immediate availability"
            stats.setNextRefillTime(0);
        }
        
        if (isConsumptionCheck) {
            if (allowed) {
                stats.setMessage("Request allowed");
            } else {
                stats.setMessage("Rate limit exceeded. Try again later.");
            }
        } else {
            stats.setMessage("Current rate limit status");
        }
        
        return stats;
    }
    
    private Bucket getOrCreateBucket(TokenBucketConfig config, String bucketKey) {
        return buckets.computeIfAbsent(bucketKey, k -> createBucket(config));
    }
    
    private Bucket createBucket(TokenBucketConfig config) {
        // Handle zero capacity case gracefully
        if (config.getCapacity() <= 0) {
            log.debug("Creating token bucket for user {} with zero capacity", config.getUserId());
            return Bucket.builder()
                .addLimit(Bandwidth.classic(1, Refill.greedy(1, Duration.ofSeconds(1))))
                .build();
        }
        
        Refill refill = switch (config.getRefillMode()) {
            case GREEDY -> Refill.greedy(
                config.getRefillTokens(),
                Duration.ofSeconds(config.getRefillPeriodSeconds())
            );
            case INTERVALLY -> Refill.intervally(
                config.getRefillTokens(),
                Duration.ofSeconds(config.getRefillPeriodSeconds())
            );
        };
        
        Bandwidth bandwidth = Bandwidth.classic(config.getCapacity(), refill);
        
        log.debug("Created token bucket for user {} with capacity={}, refill={} tokens every {} seconds, mode={}", 
                 config.getUserId(), config.getCapacity(), config.getRefillTokens(), 
                 config.getRefillPeriodSeconds(), config.getRefillMode());
        
        return Bucket.builder()
            .addLimit(bandwidth)
            .build();
    }
}