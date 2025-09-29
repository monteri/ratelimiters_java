package com.ratelimiter.ratelimiter;

import com.ratelimiter.model.dto.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class RateLimiterContractTest {

    @Test
    void testRateLimiterInterfaceContract() {
        // Test that all implementations follow the interface contract
        RateLimiter[] rateLimiters = {
            new TokenBucketRateLimiter(),
            new FixedWindowRateLimiter(),
            new SlidingWindowRateLimiter()
        };

        for (RateLimiter rateLimiter : rateLimiters) {
            testRateLimiterContract(rateLimiter);
        }
    }

    private void testRateLimiterContract(RateLimiter rateLimiter) {
        // Test 1: getSupportedType() should never return null
        assertNotNull(rateLimiter.getSupportedType(), 
            "getSupportedType() should never return null for " + rateLimiter.getClass().getSimpleName());

        // Test 2: getSupportedType() should return a valid enum value
        assertTrue(rateLimiter.getSupportedType() instanceof RateLimitConfig.RateLimitType,
            "getSupportedType() should return a valid RateLimitType enum");

        // Test 3: checkRateLimit() should never return null
        RateLimitConfig config = createValidConfig(rateLimiter.getSupportedType());
        RateLimitStats stats = rateLimiter.checkRateLimit(config);
        assertNotNull(stats, 
            "checkRateLimit() should never return null for " + rateLimiter.getClass().getSimpleName());

        // Test 4: getStats() should never return null
        RateLimitStats statsResult = rateLimiter.getStats(config);
        assertNotNull(statsResult, 
            "getStats() should never return null for " + rateLimiter.getClass().getSimpleName());

        // Test 5: RateLimitStats should have valid values
        validateRateLimitStats(stats, rateLimiter.getClass().getSimpleName());
        validateRateLimitStats(statsResult, rateLimiter.getClass().getSimpleName());
    }

    private void validateRateLimitStats(RateLimitStats stats, String rateLimiterName) {
        // Test 6: userId should not be null
        assertNotNull(stats.getUserId(), 
            "RateLimitStats.userId should not be null for " + rateLimiterName);

        // Test 7: currentTime should be positive
        assertTrue(stats.getCurrentTime() > 0, 
            "RateLimitStats.currentTime should be positive for " + rateLimiterName);

        // Test 8: remainingTokens should be non-negative
        assertTrue(stats.getRemainingTokens() >= 0, 
            "RateLimitStats.remainingTokens should be non-negative for " + rateLimiterName);

        // Test 9: availableTokens should be non-negative
        assertTrue(stats.getAvailableTokens() >= 0, 
            "RateLimitStats.availableTokens should be non-negative for " + rateLimiterName);

        // Test 10: nextRefillTime should be non-negative
        assertTrue(stats.getNextRefillTime() >= 0, 
            "RateLimitStats.nextRefillTime should be non-negative for " + rateLimiterName);

        // Test 11: message should not be null
        assertNotNull(stats.getMessage(), 
            "RateLimitStats.message should not be null for " + rateLimiterName);

        // Test 12: message should not be empty
        assertFalse(stats.getMessage().trim().isEmpty(), 
            "RateLimitStats.message should not be empty for " + rateLimiterName);

        // Test 13: remainingTokens and availableTokens should be equal
        assertEquals(stats.getRemainingTokens(), stats.getAvailableTokens(),
            "RateLimitStats.remainingTokens and availableTokens should be equal for " + rateLimiterName);
    }

    @Test
    void testRateLimiterErrorHandlingContract() {
        RateLimiter[] rateLimiters = {
            new TokenBucketRateLimiter(),
            new FixedWindowRateLimiter(),
            new SlidingWindowRateLimiter()
        };

        for (RateLimiter rateLimiter : rateLimiters) {
            testErrorHandlingContract(rateLimiter);
        }
    }

    private void testErrorHandlingContract(RateLimiter rateLimiter) {
        String rateLimiterName = rateLimiter.getClass().getSimpleName();

        // Test 1: null config should throw NullPointerException
        assertThrows(NullPointerException.class, () -> {
            rateLimiter.checkRateLimit(null);
        }, rateLimiterName + " should throw NullPointerException for null config in checkRateLimit()");

        assertThrows(NullPointerException.class, () -> {
            rateLimiter.getStats(null);
        }, rateLimiterName + " should throw NullPointerException for null config in getStats()");

        // Test 2: wrong config type should throw IllegalArgumentException
        RateLimitConfig wrongConfig = createWrongConfig(rateLimiter.getSupportedType());
        assertThrows(IllegalArgumentException.class, () -> {
            rateLimiter.checkRateLimit(wrongConfig);
        }, rateLimiterName + " should throw IllegalArgumentException for wrong config type in checkRateLimit()");

        assertThrows(IllegalArgumentException.class, () -> {
            rateLimiter.getStats(wrongConfig);
        }, rateLimiterName + " should throw IllegalArgumentException for wrong config type in getStats()");
    }

    @Test
    void testRateLimiterConsistencyContract() {
        RateLimiter[] rateLimiters = {
            new TokenBucketRateLimiter(),
            new FixedWindowRateLimiter(),
            new SlidingWindowRateLimiter()
        };

        for (RateLimiter rateLimiter : rateLimiters) {
            testConsistencyContract(rateLimiter);
        }
    }

    private void testConsistencyContract(RateLimiter rateLimiter) {
        String rateLimiterName = rateLimiter.getClass().getSimpleName();
        RateLimitConfig config = createValidConfig(rateLimiter.getSupportedType());

        // Test 1: Multiple calls to getStats() should return consistent results
        RateLimitStats stats1 = rateLimiter.getStats(config);
        RateLimitStats stats2 = rateLimiter.getStats(config);

        assertEquals(stats1.getRemainingTokens(), stats2.getRemainingTokens(),
            rateLimiterName + " getStats() should return consistent remainingTokens");
        assertEquals(stats1.getAvailableTokens(), stats2.getAvailableTokens(),
            rateLimiterName + " getStats() should return consistent availableTokens");
        assertEquals(stats1.isAllowed(), stats2.isAllowed(),
            rateLimiterName + " getStats() should return consistent allowed status");

        // Test 2: checkRateLimit() should be consistent with getStats() before consumption
        RateLimitStats beforeStats = rateLimiter.getStats(config);
        RateLimitStats checkStats = rateLimiter.checkRateLimit(config);
        RateLimitStats afterStats = rateLimiter.getStats(config);

        // After consumption, remaining tokens should be reduced by 1 (if allowed)
        if (checkStats.isAllowed()) {
            assertEquals(beforeStats.getRemainingTokens() - 1, afterStats.getRemainingTokens(),
                rateLimiterName + " remainingTokens should decrease by 1 after successful consumption");
        } else {
            assertEquals(beforeStats.getRemainingTokens(), afterStats.getRemainingTokens(),
                rateLimiterName + " remainingTokens should not change after blocked consumption");
        }
    }

    @Test
    void testRateLimiterThreadSafetyContract() throws InterruptedException {
        RateLimiter[] rateLimiters = {
            new TokenBucketRateLimiter(),
            new FixedWindowRateLimiter(),
            new SlidingWindowRateLimiter()
        };

        for (RateLimiter rateLimiter : rateLimiters) {
            testThreadSafetyContract(rateLimiter);
        }
    }

    private void testThreadSafetyContract(RateLimiter rateLimiter) throws InterruptedException {
        String rateLimiterName = rateLimiter.getClass().getSimpleName();
        RateLimitConfig config = createValidConfig(rateLimiter.getSupportedType());

        int threadCount = 5;
        int requestsPerThread = 10;
        Thread[] threads = new Thread[threadCount];

        // Create threads that make concurrent requests
        for (int i = 0; i < threadCount; i++) {
            threads[i] = new Thread(() -> {
                for (int j = 0; j < requestsPerThread; j++) {
                    try {
                        RateLimitStats stats = rateLimiter.checkRateLimit(config);
                        assertNotNull(stats, rateLimiterName + " should handle concurrent access safely");
                    } catch (Exception e) {
                        fail(rateLimiterName + " should not throw exceptions during concurrent access: " + e.getMessage());
                    }
                }
            });
        }

        // Start all threads
        for (Thread thread : threads) {
            thread.start();
        }

        // Wait for all threads to complete
        for (Thread thread : threads) {
            thread.join();
        }

        // Verify final state is consistent
        RateLimitStats finalStats = rateLimiter.getStats(config);
        assertNotNull(finalStats, rateLimiterName + " should maintain consistent state after concurrent access");
        assertTrue(finalStats.getRemainingTokens() >= 0, 
            rateLimiterName + " should maintain non-negative remaining tokens after concurrent access");
    }

    private RateLimitConfig createValidConfig(RateLimitConfig.RateLimitType type) {
        return switch (type) {
            case TOKEN_BUCKET -> new TokenBucketConfig("testUser", 10, 5, 10);
            case FIXED_WINDOW -> new FixedWindowConfig("testUser", 10, 60);
            case SLIDING_WINDOW -> new SlidingWindowConfig("testUser", 10, 60, 10);
        };
    }

    private RateLimitConfig createWrongConfig(RateLimitConfig.RateLimitType type) {
        // Create a config with a different type than expected
        return switch (type) {
            case TOKEN_BUCKET -> new FixedWindowConfig("testUser", 10, 60);
            case FIXED_WINDOW -> new TokenBucketConfig("testUser", 10, 5, 10);
            case SLIDING_WINDOW -> new TokenBucketConfig("testUser", 10, 5, 10);
        };
    }
}
