package com.ratelimiter.ratelimiter;

import com.ratelimiter.model.dto.RateLimitConfig;
import com.ratelimiter.model.dto.RateLimitStats;
import com.ratelimiter.model.dto.TokenBucketConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class TokenBucketRateLimiterTest {

    private TokenBucketRateLimiter rateLimiter;
    private static final String TEST_USER_ID = "testUser";
    private static final int TEST_CAPACITY = 10;
    private static final int TEST_REFILL_TOKENS = 5;
    private static final long TEST_REFILL_PERIOD_SECONDS = 10;

    @BeforeEach
    void setUp() {
        rateLimiter = new TokenBucketRateLimiter();
    }

    @Test
    void testGetSupportedType() {
        assertEquals(RateLimitConfig.RateLimitType.TOKEN_BUCKET, rateLimiter.getSupportedType());
    }

    @Test
    void testCheckRateLimitWithValidConfig() {
        TokenBucketConfig config = new TokenBucketConfig(
            TEST_USER_ID, TEST_CAPACITY, TEST_REFILL_TOKENS, TEST_REFILL_PERIOD_SECONDS
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);

        assertNotNull(stats);
        assertEquals(TEST_USER_ID, stats.getUserId());
        assertTrue(stats.isAllowed());
        assertEquals(TEST_CAPACITY - 1, stats.getRemainingTokens());
        assertEquals(TEST_CAPACITY - 1, stats.getAvailableTokens());
        assertEquals("Request allowed", stats.getMessage());
        assertTrue(stats.getCurrentTime() > 0);
    }

    @Test
    void testCheckRateLimitWithInvalidConfig() {
        RateLimitConfig invalidConfig = new TokenBucketConfig("user", 5, 2, 5) {
            // Override to return wrong type
            @Override
            public RateLimitType getType() {
                return RateLimitType.FIXED_WINDOW;
            }
        };

        assertThrows(IllegalArgumentException.class, () -> {
            rateLimiter.checkRateLimit(invalidConfig);
        });
    }

    @Test
    void testCheckRateLimitWithNullConfig() {
        assertThrows(NullPointerException.class, () -> {
            rateLimiter.checkRateLimit(null);
        });
    }

    @Test
    void testCheckRateLimitExhaustsCapacity() {
        TokenBucketConfig config = new TokenBucketConfig(
            TEST_USER_ID, 2, 1, 1
        );

        // First request should be allowed
        RateLimitStats stats1 = rateLimiter.checkRateLimit(config);
        assertTrue(stats1.isAllowed());
        assertEquals(1, stats1.getRemainingTokens());

        // Second request should be allowed
        RateLimitStats stats2 = rateLimiter.checkRateLimit(config);
        assertTrue(stats2.isAllowed());
        assertEquals(0, stats2.getRemainingTokens());

        // Third request should be blocked
        RateLimitStats stats3 = rateLimiter.checkRateLimit(config);
        assertFalse(stats3.isAllowed());
        assertEquals(0, stats3.getRemainingTokens());
        assertEquals("Rate limit exceeded. Try again later.", stats3.getMessage());
    }

    @Test
    void testGetStatsWithValidConfig() {
        TokenBucketConfig config = new TokenBucketConfig(
            TEST_USER_ID, TEST_CAPACITY, TEST_REFILL_TOKENS, TEST_REFILL_PERIOD_SECONDS
        );

        RateLimitStats stats = rateLimiter.getStats(config);

        assertNotNull(stats);
        assertEquals(TEST_USER_ID, stats.getUserId());
        assertTrue(stats.isAllowed());
        assertEquals(TEST_CAPACITY, stats.getRemainingTokens());
        assertEquals(TEST_CAPACITY, stats.getAvailableTokens());
        assertEquals("Current rate limit status", stats.getMessage());
        assertTrue(stats.getCurrentTime() > 0);
    }

    @Test
    void testGetStatsWithNonExistentUser() {
        TokenBucketConfig config = new TokenBucketConfig(
            "nonExistentUser", TEST_CAPACITY, TEST_REFILL_TOKENS, TEST_REFILL_PERIOD_SECONDS
        );

        RateLimitStats stats = rateLimiter.getStats(config);

        assertNotNull(stats);
        assertEquals("nonExistentUser", stats.getUserId());
        assertTrue(stats.isAllowed());
        assertEquals(TEST_CAPACITY, stats.getRemainingTokens());
        assertEquals(TEST_CAPACITY, stats.getAvailableTokens());
        assertEquals("Current rate limit status", stats.getMessage());
    }

    @Test
    void testGetStatsWithInvalidConfig() {
        RateLimitConfig invalidConfig = new TokenBucketConfig("user", 5, 2, 5) {
            @Override
            public RateLimitType getType() {
                return RateLimitType.FIXED_WINDOW;
            }
        };

        assertThrows(IllegalArgumentException.class, () -> {
            rateLimiter.getStats(invalidConfig);
        });
    }

    @Test
    void testGreedyRefillMode() {
        TokenBucketConfig config = new TokenBucketConfig(
            TEST_USER_ID, 5, 2, 1, RateLimitConfig.RefillMode.GREEDY
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);
        assertTrue(stats.isAllowed());
        assertEquals(4, stats.getRemainingTokens());
    }

    @Test
    void testIntervallyRefillMode() {
        TokenBucketConfig config = new TokenBucketConfig(
            TEST_USER_ID, 5, 2, 1, RateLimitConfig.RefillMode.INTERVALLY
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);
        assertTrue(stats.isAllowed());
        assertEquals(4, stats.getRemainingTokens());
    }

    @Test
    void testMultipleUsers() {
        TokenBucketConfig config1 = new TokenBucketConfig(
            "user1", 3, 1, 1
        );
        TokenBucketConfig config2 = new TokenBucketConfig(
            "user2", 5, 2, 2
        );

        RateLimitStats stats1 = rateLimiter.checkRateLimit(config1);
        RateLimitStats stats2 = rateLimiter.checkRateLimit(config2);

        assertTrue(stats1.isAllowed());
        assertEquals(2, stats1.getRemainingTokens());

        assertTrue(stats2.isAllowed());
        assertEquals(4, stats2.getRemainingTokens());
    }

    @Test
    void testNextRefillTimeCalculation() {
        TokenBucketConfig config = new TokenBucketConfig(
            TEST_USER_ID, 1, 1, 1
        );

        // Exhaust the bucket
        rateLimiter.checkRateLimit(config);

        // Check stats - should show next refill time
        RateLimitStats stats = rateLimiter.getStats(config);
        assertFalse(stats.isAllowed());
        assertTrue(stats.getNextRefillTime() > stats.getCurrentTime());
    }

    @Test
    void testZeroCapacity() {
        TokenBucketConfig config = new TokenBucketConfig(
            TEST_USER_ID, 0, 1, 1
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);
        assertFalse(stats.isAllowed());
        assertEquals(0, stats.getRemainingTokens());
    }

    @Test
    void testLargeCapacity() {
        TokenBucketConfig config = new TokenBucketConfig(
            TEST_USER_ID, 1000, 100, 10
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);
        assertTrue(stats.isAllowed());
        assertEquals(999, stats.getRemainingTokens());
    }

    @Test
    void testConcurrentAccess() throws InterruptedException {
        TokenBucketConfig config = new TokenBucketConfig(
            TEST_USER_ID, 100, 10, 1
        );

        int threadCount = 10;
        int requestsPerThread = 10;
        Thread[] threads = new Thread[threadCount];

        for (int i = 0; i < threadCount; i++) {
            threads[i] = new Thread(() -> {
                for (int j = 0; j < requestsPerThread; j++) {
                    RateLimitStats stats = rateLimiter.checkRateLimit(config);
                    assertNotNull(stats);
                }
            });
        }

        for (Thread thread : threads) {
            thread.start();
        }

        for (Thread thread : threads) {
            thread.join();
        }

        // Check final stats
        RateLimitStats finalStats = rateLimiter.getStats(config);
        assertNotNull(finalStats);
        // Should have consumed some tokens but not exceeded capacity
        assertTrue(finalStats.getRemainingTokens() >= 0);
    }
}
