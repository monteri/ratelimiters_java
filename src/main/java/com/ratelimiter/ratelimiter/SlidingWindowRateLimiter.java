package com.ratelimiter.ratelimiter;

import com.ratelimiter.model.dto.RateLimitConfig;
import com.ratelimiter.model.dto.RateLimitStats;
import com.ratelimiter.model.dto.SlidingWindowConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Sliding Window rate limiter implementation.
 * Provides more accurate rate limiting by using multiple segments within a window.
 */
@Component
@Slf4j
public class SlidingWindowRateLimiter implements RateLimiter {
    
    private static final int MILLISECONDS_PER_SECOND = 1000;
    
    private final ConcurrentMap<String, SlidingWindowData> windows = new ConcurrentHashMap<>();
    
    @Override
    public RateLimitStats checkRateLimit(RateLimitConfig config) {
        if (config == null) {
            throw new NullPointerException("Config cannot be null");
        }
        if (!(config instanceof SlidingWindowConfig)) {
            throw new IllegalArgumentException("SlidingWindowRateLimiter requires SlidingWindowConfig");
        }
        SlidingWindowConfig slidingConfig = (SlidingWindowConfig) config;
        if (slidingConfig.getType() != RateLimitConfig.RateLimitType.SLIDING_WINDOW) {
            throw new IllegalArgumentException("SlidingWindowRateLimiter requires SLIDING_WINDOW type");
        }
        
        String windowKey = slidingConfig.getUserId() + "_" + slidingConfig.getType();
        SlidingWindowData window = getOrCreateWindow(slidingConfig, windowKey);
        
        long currentTime = System.currentTimeMillis();

        boolean allowed = window.addRequest(currentTime, slidingConfig.getCapacity());
        
        RateLimitStats stats = generateStatsFromWindow(window, slidingConfig.getUserId(), allowed, slidingConfig.getCapacity());
        
        log.debug("Sliding window rate limit check for user {}: allowed={}, count={}/{}, segments={}", 
                 slidingConfig.getUserId(), allowed, window.getCurrentCount(), slidingConfig.getCapacity(), slidingConfig.getSegments());
        
        return stats;
    }
    
    @Override
    public RateLimitStats getStats(RateLimitConfig config) {
        if (config == null) {
            throw new NullPointerException("Config cannot be null");
        }
        if (!(config instanceof SlidingWindowConfig)) {
            throw new IllegalArgumentException("SlidingWindowRateLimiter requires SlidingWindowConfig");
        }
        SlidingWindowConfig slidingConfig = (SlidingWindowConfig) config;
        if (slidingConfig.getType() != RateLimitConfig.RateLimitType.SLIDING_WINDOW) {
            throw new IllegalArgumentException("SlidingWindowRateLimiter requires SLIDING_WINDOW type");
        }
        
        String windowKey = slidingConfig.getUserId() + "_" + slidingConfig.getType();
        SlidingWindowData window = windows.get(windowKey);
        
        if (window == null) {
            long currentTime = System.currentTimeMillis();
            return new RateLimitStats(slidingConfig.getUserId(), slidingConfig.getCapacity(), slidingConfig.getCapacity(), currentTime, currentTime, true, "Current rate limit status");
        }
        
        long currentTime = System.currentTimeMillis();
        window.updateWindow(currentTime);
        
        int currentCount = window.getCurrentCount();
        boolean allowed = currentCount < slidingConfig.getCapacity();
        return generateStatsFromWindow(window, slidingConfig.getUserId(), allowed, slidingConfig.getCapacity());
    }
    
    @Override
    public RateLimitConfig.RateLimitType getSupportedType() {
        return RateLimitConfig.RateLimitType.SLIDING_WINDOW;
    }
    
    private SlidingWindowData getOrCreateWindow(SlidingWindowConfig config, String windowKey) {
        return windows.computeIfAbsent(windowKey, k -> new SlidingWindowData(config.getWindowSizeSeconds(), config.getSegments()));
    }
    
    private RateLimitStats generateStatsFromWindow(SlidingWindowData window, String userId, boolean allowed, int capacity) {
        RateLimitStats stats = new RateLimitStats();
        stats.setUserId(userId);
        stats.setCurrentTime(System.currentTimeMillis());
        
        int currentCount = window.getCurrentCount();
        long remaining = Math.max(0, capacity - currentCount);
        
        stats.setAllowed(allowed);
        stats.setRemainingTokens(remaining);
        stats.setAvailableTokens(remaining);

        long nextSegmentTime = window.getNextSegmentTime();
        stats.setNextRefillTime(nextSegmentTime);
        
        stats.setMessage(allowed ? "Request allowed" : "Rate limit exceeded. Try again later.");
        
        return stats;
    }
    
    /**
     * Data structure to hold sliding window information
     */
    private static class SlidingWindowData {
        private final long windowSizeMillis;
        private final int segments;
        private final long segmentSizeMillis;
        private final int[] segmentCounts;
        private final long[] segmentTimes;
        private int currentSegment;
        private long windowStart;
        
        public SlidingWindowData(long windowSizeSeconds, int segments) {
            this.windowSizeMillis = windowSizeSeconds * MILLISECONDS_PER_SECOND;
            this.segments = segments;
            this.segmentSizeMillis = windowSizeMillis / segments;
            this.segmentCounts = new int[segments];
            this.segmentTimes = new long[segments];
            this.currentSegment = 0;
            this.windowStart = System.currentTimeMillis();
        }
        
        public boolean addRequest(long currentTime, int capacity) {
            updateWindow(currentTime);
            
            if (getCurrentCount() < capacity) {
                segmentCounts[currentSegment]++;
                segmentTimes[currentSegment] = currentTime;
                return true;
            }
            
            return false;
        }
        
        public void updateWindow(long currentTime) {
            long windowStartTime = currentTime - windowSizeMillis;
            
            for (int i = 0; i < segments; i++) {
                if (segmentTimes[i] > 0 && segmentTimes[i] < windowStartTime) {
                    segmentCounts[i] = 0;
                    segmentTimes[i] = 0;
                }
            }

            long timePassed = currentTime - windowStart;
            int segmentsToAdvance = (int) (timePassed / segmentSizeMillis);
            
            if (segmentsToAdvance > 0) {
                currentSegment = (currentSegment + segmentsToAdvance) % segments;
                windowStart += segmentsToAdvance * segmentSizeMillis;
            }
        }
        
        public int getCurrentCount() {
            long currentTime = System.currentTimeMillis();
            long windowStartTime = currentTime - windowSizeMillis;
            
            int total = 0;
            for (int i = 0; i < segments; i++) {
                if (segmentTimes[i] > 0 && segmentTimes[i] >= windowStartTime) {
                    total += segmentCounts[i];
                }
            }
            return total;
        }
        
        public long getNextSegmentTime() {
            long currentTime = System.currentTimeMillis();
            long windowStartTime = currentTime - windowSizeMillis;
            
            // Find the oldest request that's still within the window
            long oldestRequestTime = Long.MAX_VALUE;
            for (int i = 0; i < segments; i++) {
                if (segmentTimes[i] > 0 && segmentTimes[i] >= windowStartTime) {
                    if (segmentTimes[i] < oldestRequestTime) {
                        oldestRequestTime = segmentTimes[i];
                    }
                }
            }
            
            if (oldestRequestTime == Long.MAX_VALUE) {
                return currentTime;
            }
            
            return oldestRequestTime + windowSizeMillis;
        }
    }
}

