package com.ratelimiter.ratelimiter;

import com.ratelimiter.model.dto.FixedWindowConfig;
import com.ratelimiter.model.dto.RateLimitConfig;
import com.ratelimiter.model.dto.RateLimitStats;
import com.ratelimiter.model.dto.RateLimitConfig.RateLimitType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Fixed Window rate limiter implementation.
 * Allows a fixed number of requests per time window.
 */
@Component
@Slf4j
public class FixedWindowRateLimiter implements RateLimiter {
    
    private static final int MILLISECONDS_PER_SECOND = 1000;
    
    private final ConcurrentMap<String, WindowData> windows = new ConcurrentHashMap<>();
    
    @Override
    public RateLimitStats checkRateLimit(RateLimitConfig config) {
        if (config == null) {
            throw new NullPointerException("Config cannot be null");
        }
        if (!(config instanceof FixedWindowConfig)) {
            throw new IllegalArgumentException("FixedWindowRateLimiter requires FixedWindowConfig");
        }
        
        FixedWindowConfig fixedConfig = (FixedWindowConfig) config;
        if (fixedConfig.getType() != RateLimitType.FIXED_WINDOW) {
            throw new IllegalArgumentException("FixedWindowRateLimiter requires FIXED_WINDOW type");
        }
        String windowKey = fixedConfig.getUserId() + "_" + fixedConfig.getType();
        WindowData window = getOrCreateWindow(fixedConfig, windowKey);
        
        long currentTime = System.currentTimeMillis();
        long windowStart = getWindowStart(currentTime, fixedConfig.getWindowSizeSeconds());

        if (window.getWindowStart() != windowStart) {
            window.reset(windowStart);
        }

        boolean allowed = window.getRequestCount() < fixedConfig.getCapacity();
        
        if (allowed) {
            window.incrementRequestCount();
        }
        
        RateLimitStats stats = generateStatsFromWindow(window, fixedConfig.getUserId(), allowed, fixedConfig.getCapacity(), fixedConfig.getWindowSizeSeconds());
        
        log.debug("Fixed window rate limit check for user {}: allowed={}, count={}/{}, windowStart={}", 
                 fixedConfig.getUserId(), allowed, window.getRequestCount(), fixedConfig.getCapacity(), windowStart);
        
        return stats;
    }
    
    @Override
    public RateLimitStats getStats(RateLimitConfig config) {
        if (config == null) {
            throw new NullPointerException("Config cannot be null");
        }
        if (!(config instanceof FixedWindowConfig)) {
            throw new IllegalArgumentException("FixedWindowRateLimiter requires FixedWindowConfig");
        }
        
        FixedWindowConfig fixedConfig = (FixedWindowConfig) config;
        if (fixedConfig.getType() != RateLimitType.FIXED_WINDOW) {
            throw new IllegalArgumentException("FixedWindowRateLimiter requires FIXED_WINDOW type");
        }
        String windowKey = fixedConfig.getUserId() + "_" + fixedConfig.getType();
        WindowData window = windows.get(windowKey);
        
            if (window == null) {
                long currentTime = System.currentTimeMillis();
                long windowStart = getWindowStart(currentTime, fixedConfig.getWindowSizeSeconds());
                long nextRefillTime = windowStart + (fixedConfig.getWindowSizeSeconds() * MILLISECONDS_PER_SECOND);
                return new RateLimitStats(fixedConfig.getUserId(), fixedConfig.getCapacity(), fixedConfig.getCapacity(), nextRefillTime, currentTime, true, "Current rate limit status");
            }
        
        long currentTime = System.currentTimeMillis();
        long windowStart = getWindowStart(currentTime, fixedConfig.getWindowSizeSeconds());
        
            if (window.getWindowStart() != windowStart) {
                // Window has reset, return stats for a new, empty window
                long nextRefillTime = windowStart + (fixedConfig.getWindowSizeSeconds() * MILLISECONDS_PER_SECOND);
                return new RateLimitStats(fixedConfig.getUserId(), fixedConfig.getCapacity(), fixedConfig.getCapacity(), nextRefillTime, currentTime, true, "Current rate limit status");
            }
        
        int currentCount = window.getRequestCount();
        boolean allowed = currentCount < fixedConfig.getCapacity();
        return generateStatsFromWindow(window, fixedConfig.getUserId(), allowed, fixedConfig.getCapacity(), fixedConfig.getWindowSizeSeconds());
    }
    
    @Override
    public RateLimitConfig.RateLimitType getSupportedType() {
        return RateLimitConfig.RateLimitType.FIXED_WINDOW;
    }
    
    private WindowData getOrCreateWindow(FixedWindowConfig config, String windowKey) {
        return windows.computeIfAbsent(windowKey, k -> {
            long currentTime = System.currentTimeMillis();
            long windowStart = getWindowStart(currentTime, config.getWindowSizeSeconds());
            return new WindowData(windowStart);
        });
    }
    
    private long getWindowStart(long currentTime, long windowSizeSeconds) {
        long windowSizeMillis = windowSizeSeconds * MILLISECONDS_PER_SECOND;
        return (currentTime / windowSizeMillis) * windowSizeMillis;
    }
    
    private RateLimitStats generateStatsFromWindow(WindowData window, String userId, boolean allowed, int capacity, long windowSizeSeconds) {
        RateLimitStats stats = new RateLimitStats();
        stats.setUserId(userId);
        long currentTime = System.currentTimeMillis();
        stats.setCurrentTime(currentTime);
        
        int currentCount = window.getRequestCount();
        long remaining = Math.max(0, capacity - currentCount);
        
        stats.setAllowed(allowed);
        stats.setRemainingTokens(remaining);
        stats.setAvailableTokens(remaining);

        // Calculate next refill time as when the current window ends
        long nextRefillTime = window.getWindowStart() + (windowSizeSeconds * MILLISECONDS_PER_SECOND);
        stats.setNextRefillTime(nextRefillTime);
        
        stats.setMessage(allowed ? "Request allowed" : "Rate limit exceeded. Try again in next window.");
        
        return stats;
    }
    
    /**
     * Data structure to hold window information
     */
    private static class WindowData {
        private long windowStart;
        private int requestCount;
        
        public WindowData(long windowStart) {
            this.windowStart = windowStart;
            this.requestCount = 0;
        }
        
        public void reset(long newWindowStart) {
            this.windowStart = newWindowStart;
            this.requestCount = 0;
        }
        
        public void incrementRequestCount() {
            this.requestCount++;
        }
        
        public long getWindowStart() { return windowStart; }
        public int getRequestCount() { return requestCount; }
    }
}

