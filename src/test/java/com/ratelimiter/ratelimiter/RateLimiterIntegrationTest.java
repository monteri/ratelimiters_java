package com.ratelimiter.ratelimiter;

import com.ratelimiter.model.dto.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class RateLimiterIntegrationTest {

    private TokenBucketRateLimiter tokenBucketRateLimiter;
    private FixedWindowRateLimiter fixedWindowRateLimiter;
    private SlidingWindowRateLimiter slidingWindowRateLimiter;

    @BeforeEach
    void setUp() {
        tokenBucketRateLimiter = new TokenBucketRateLimiter();
        fixedWindowRateLimiter = new FixedWindowRateLimiter();
        slidingWindowRateLimiter = new SlidingWindowRateLimiter();
    }

    @Test
    void testAllRateLimitersImplementInterface() {
        List<RateLimiter> rateLimiters = List.of(
            tokenBucketRateLimiter,
            fixedWindowRateLimiter,
            slidingWindowRateLimiter
        );

        for (RateLimiter rateLimiter : rateLimiters) {
            assertNotNull(rateLimiter.getSupportedType());
            assertNotNull(rateLimiter.checkRateLimit(createValidConfig(rateLimiter.getSupportedType())));
            assertNotNull(rateLimiter.getStats(createValidConfig(rateLimiter.getSupportedType())));
        }
    }

    @Test
    void testTokenBucketVsFixedWindowBehavior() {
        String userId = "comparisonUser";
        int capacity = 3;
        
        TokenBucketConfig tokenBucketConfig = new TokenBucketConfig(
            userId, capacity, 1, 1
        );
        FixedWindowConfig fixedWindowConfig = new FixedWindowConfig(
            userId, capacity, 1
        );

        // Both should allow the same number of requests initially
        for (int i = 0; i < capacity; i++) {
            RateLimitStats tokenStats = tokenBucketRateLimiter.checkRateLimit(tokenBucketConfig);
            RateLimitStats fixedStats = fixedWindowRateLimiter.checkRateLimit(fixedWindowConfig);
            
            assertTrue(tokenStats.isAllowed());
            assertTrue(fixedStats.isAllowed());
        }

        // Both should block the next request
        RateLimitStats tokenStats = tokenBucketRateLimiter.checkRateLimit(tokenBucketConfig);
        RateLimitStats fixedStats = fixedWindowRateLimiter.checkRateLimit(fixedWindowConfig);
        
        assertFalse(tokenStats.isAllowed());
        assertFalse(fixedStats.isAllowed());
    }

    @Test
    void testSlidingWindowVsFixedWindowAccuracy() throws InterruptedException {
        String userId = "accuracyUser";
        int capacity = 2;
        long windowSize = 2; // 2 seconds
        
        FixedWindowConfig fixedConfig = new FixedWindowConfig(userId, capacity, windowSize);
        SlidingWindowConfig slidingConfig = new SlidingWindowConfig(userId, capacity, windowSize, 4);

        // Exhaust both rate limiters
        fixedWindowRateLimiter.checkRateLimit(fixedConfig);
        fixedWindowRateLimiter.checkRateLimit(fixedConfig);
        
        slidingWindowRateLimiter.checkRateLimit(slidingConfig);
        slidingWindowRateLimiter.checkRateLimit(slidingConfig);

        // Both should be blocked
        assertFalse(fixedWindowRateLimiter.checkRateLimit(fixedConfig).isAllowed());
        assertFalse(slidingWindowRateLimiter.checkRateLimit(slidingConfig).isAllowed());

        // Wait for half the window (1 second)
        Thread.sleep(1000);

        // Fixed window should still be blocked
        assertFalse(fixedWindowRateLimiter.checkRateLimit(fixedConfig).isAllowed());

        // Sliding window should allow a request (more accurate)
        assertTrue(slidingWindowRateLimiter.checkRateLimit(slidingConfig).isAllowed());
    }

    @Test
    void testRateLimiterTypeConsistency() {
        assertEquals(RateLimitConfig.RateLimitType.TOKEN_BUCKET, tokenBucketRateLimiter.getSupportedType());
        assertEquals(RateLimitConfig.RateLimitType.FIXED_WINDOW, fixedWindowRateLimiter.getSupportedType());
        assertEquals(RateLimitConfig.RateLimitType.SLIDING_WINDOW, slidingWindowRateLimiter.getSupportedType());
    }

    @Test
    void testCrossUserIsolation() {
        String user1 = "user1";
        String user2 = "user2";
        int capacity = 1;

        TokenBucketConfig config1 = new TokenBucketConfig(user1, capacity, 1, 1);
        TokenBucketConfig config2 = new TokenBucketConfig(user2, capacity, 1, 1);

        // User1 exhausts their limit
        RateLimitStats stats1 = tokenBucketRateLimiter.checkRateLimit(config1);
        assertTrue(stats1.isAllowed());

        // User2 should still be able to make requests
        RateLimitStats stats2 = tokenBucketRateLimiter.checkRateLimit(config2);
        assertTrue(stats2.isAllowed());

        // User1 should be blocked
        RateLimitStats stats3 = tokenBucketRateLimiter.checkRateLimit(config1);
        assertFalse(stats3.isAllowed());

        // User2 should still be allowed
        RateLimitStats stats4 = tokenBucketRateLimiter.checkRateLimit(config2);
        assertFalse(stats4.isAllowed()); // Now blocked after second request
    }

    @Test
    void testStatsConsistency() {
        String userId = "statsUser";
        TokenBucketConfig config = new TokenBucketConfig(userId, 5, 2, 1);

        // Get initial stats
        RateLimitStats initialStats = tokenBucketRateLimiter.getStats(config);
        assertTrue(initialStats.isAllowed());
        assertEquals(5, initialStats.getRemainingTokens());

        // Make a request
        RateLimitStats requestStats = tokenBucketRateLimiter.checkRateLimit(config);
        assertTrue(requestStats.isAllowed());
        assertEquals(4, requestStats.getRemainingTokens());

        // Get stats again - should be consistent
        RateLimitStats finalStats = tokenBucketRateLimiter.getStats(config);
        assertTrue(finalStats.isAllowed());
        assertEquals(4, finalStats.getRemainingTokens());
    }

    @Test
    void testErrorHandlingConsistency() {
        // All rate limiters should handle null configs consistently
        assertThrows(NullPointerException.class, () -> {
            tokenBucketRateLimiter.checkRateLimit(null);
        });
        assertThrows(NullPointerException.class, () -> {
            fixedWindowRateLimiter.checkRateLimit(null);
        });
        assertThrows(NullPointerException.class, () -> {
            slidingWindowRateLimiter.checkRateLimit(null);
        });

        // All should handle wrong config types consistently
        TokenBucketConfig wrongConfig = new TokenBucketConfig("user", 5, 2, 1) {
            @Override
            public RateLimitType getType() {
                return RateLimitType.FIXED_WINDOW;
            }
        };

        assertThrows(IllegalArgumentException.class, () -> {
            tokenBucketRateLimiter.checkRateLimit(wrongConfig);
        });
    }

    @Test
    void testPerformanceCharacteristics() {
        String userId = "perfUser";
        int iterations = 1000;

        TokenBucketConfig tokenConfig = new TokenBucketConfig(userId, 1000, 100, 1);
        FixedWindowConfig fixedConfig = new FixedWindowConfig(userId, 1000, 60);
        SlidingWindowConfig slidingConfig = new SlidingWindowConfig(userId, 1000, 60, 10);

        // Test token bucket performance
        long startTime = System.currentTimeMillis();
        for (int i = 0; i < iterations; i++) {
            tokenBucketRateLimiter.checkRateLimit(tokenConfig);
        }
        long tokenBucketTime = System.currentTimeMillis() - startTime;

        // Test fixed window performance
        startTime = System.currentTimeMillis();
        for (int i = 0; i < iterations; i++) {
            fixedWindowRateLimiter.checkRateLimit(fixedConfig);
        }
        long fixedWindowTime = System.currentTimeMillis() - startTime;

        // Test sliding window performance
        startTime = System.currentTimeMillis();
        for (int i = 0; i < iterations; i++) {
            slidingWindowRateLimiter.checkRateLimit(slidingConfig);
        }
        long slidingWindowTime = System.currentTimeMillis() - startTime;

        // All should complete within reasonable time (less than 1 second for 1000 iterations)
        assertTrue(tokenBucketTime < 1000, "Token bucket too slow: " + tokenBucketTime + "ms");
        assertTrue(fixedWindowTime < 1000, "Fixed window too slow: " + fixedWindowTime + "ms");
        assertTrue(slidingWindowTime < 1000, "Sliding window too slow: " + slidingWindowTime + "ms");

        System.out.println("Performance results for " + iterations + " iterations:");
        System.out.println("Token Bucket: " + tokenBucketTime + "ms");
        System.out.println("Fixed Window: " + fixedWindowTime + "ms");
        System.out.println("Sliding Window: " + slidingWindowTime + "ms");
    }

    @Test
    void testEdgeCases() {
        // Test with minimum values
        TokenBucketConfig minConfig = new TokenBucketConfig("minUser", 1, 1, 1);
        RateLimitStats stats = tokenBucketRateLimiter.checkRateLimit(minConfig);
        assertTrue(stats.isAllowed());
        assertEquals(0, stats.getRemainingTokens());

        // Test with large values
        TokenBucketConfig largeConfig = new TokenBucketConfig("largeUser", 10000, 1000, 3600);
        stats = tokenBucketRateLimiter.checkRateLimit(largeConfig);
        assertTrue(stats.isAllowed());
        assertEquals(9999, stats.getRemainingTokens());
    }

    private RateLimitConfig createValidConfig(RateLimitConfig.RateLimitType type) {
        return switch (type) {
            case TOKEN_BUCKET -> new TokenBucketConfig("testUser", 10, 5, 10);
            case FIXED_WINDOW -> new FixedWindowConfig("testUser", 10, 60);
            case SLIDING_WINDOW -> new SlidingWindowConfig("testUser", 10, 60, 10);
        };
    }
}
