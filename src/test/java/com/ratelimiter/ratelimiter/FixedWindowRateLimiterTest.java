package com.ratelimiter.ratelimiter;

import com.ratelimiter.model.dto.FixedWindowConfig;
import com.ratelimiter.model.dto.RateLimitConfig;
import com.ratelimiter.model.dto.RateLimitStats;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class FixedWindowRateLimiterTest {

    private FixedWindowRateLimiter rateLimiter;
    private static final String TEST_USER_ID = "testUser";
    private static final int TEST_CAPACITY = 5;
    private static final long TEST_WINDOW_SIZE_SECONDS = 60;

    @BeforeEach
    void setUp() {
        rateLimiter = new FixedWindowRateLimiter();
    }

    @Test
    void testGetSupportedType() {
        assertEquals(RateLimitConfig.RateLimitType.FIXED_WINDOW, rateLimiter.getSupportedType());
    }

    @Test
    void testCheckRateLimitWithValidConfig() {
        FixedWindowConfig config = new FixedWindowConfig(
            TEST_USER_ID, TEST_CAPACITY, TEST_WINDOW_SIZE_SECONDS
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);

        assertNotNull(stats);
        assertEquals(TEST_USER_ID, stats.getUserId());
        assertTrue(stats.isAllowed());
        assertEquals(TEST_CAPACITY - 1, stats.getRemainingTokens());
        assertEquals(TEST_CAPACITY - 1, stats.getAvailableTokens());
        assertEquals("Request allowed", stats.getMessage());
        assertTrue(stats.getCurrentTime() > 0);
        assertTrue(stats.getNextRefillTime() > stats.getCurrentTime());
    }

    @Test
    void testCheckRateLimitWithInvalidConfig() {
        RateLimitConfig invalidConfig = new FixedWindowConfig("user", 5, 60) {
            @Override
            public RateLimitType getType() {
                return RateLimitType.TOKEN_BUCKET;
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
        FixedWindowConfig config = new FixedWindowConfig(
            TEST_USER_ID, 2, TEST_WINDOW_SIZE_SECONDS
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
        assertEquals("Rate limit exceeded. Try again in next window.", stats3.getMessage());
    }

    @Test
    void testCheckRateLimitCapacityOne() {
        FixedWindowConfig config = new FixedWindowConfig(
            TEST_USER_ID, 1, TEST_WINDOW_SIZE_SECONDS
        );

        // First request should be allowed
        RateLimitStats stats1 = rateLimiter.checkRateLimit(config);
        assertTrue(stats1.isAllowed());
        assertEquals(0, stats1.getRemainingTokens());

        // Second request should be blocked
        RateLimitStats stats2 = rateLimiter.checkRateLimit(config);
        assertFalse(stats2.isAllowed());
        assertEquals(0, stats2.getRemainingTokens());
    }

    @Test
    void testGetStatsWithValidConfig() {
        FixedWindowConfig config = new FixedWindowConfig(
            TEST_USER_ID, TEST_CAPACITY, TEST_WINDOW_SIZE_SECONDS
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
        FixedWindowConfig config = new FixedWindowConfig(
            "nonExistentUser", TEST_CAPACITY, TEST_WINDOW_SIZE_SECONDS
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
        RateLimitConfig invalidConfig = new FixedWindowConfig("user", 5, 60) {
            @Override
            public RateLimitType getType() {
                return RateLimitType.TOKEN_BUCKET;
            }
        };

        assertThrows(IllegalArgumentException.class, () -> {
            rateLimiter.getStats(invalidConfig);
        });
    }

    @Test
    void testMultipleUsers() {
        FixedWindowConfig config1 = new FixedWindowConfig(
            "user1", 3, TEST_WINDOW_SIZE_SECONDS
        );
        FixedWindowConfig config2 = new FixedWindowConfig(
            "user2", 5, TEST_WINDOW_SIZE_SECONDS
        );

        RateLimitStats stats1 = rateLimiter.checkRateLimit(config1);
        RateLimitStats stats2 = rateLimiter.checkRateLimit(config2);

        assertTrue(stats1.isAllowed());
        assertEquals(2, stats1.getRemainingTokens());

        assertTrue(stats2.isAllowed());
        assertEquals(4, stats2.getRemainingTokens());
    }

    @Test
    void testWindowReset() throws InterruptedException {
        FixedWindowConfig config = new FixedWindowConfig(
            TEST_USER_ID, 1, 1 // 1 second window
        );

        // Exhaust the capacity
        RateLimitStats stats1 = rateLimiter.checkRateLimit(config);
        assertTrue(stats1.isAllowed());

        RateLimitStats stats2 = rateLimiter.checkRateLimit(config);
        assertFalse(stats2.isAllowed());

        // Wait for window to reset (1 second + small buffer)
        Thread.sleep(1100);

        // Should be allowed again after window reset
        RateLimitStats stats3 = rateLimiter.checkRateLimit(config);
        assertTrue(stats3.isAllowed());
        assertEquals(0, stats3.getRemainingTokens());
    }

    @Test
    void testNextRefillTimeCalculation() {
        FixedWindowConfig config = new FixedWindowConfig(
            TEST_USER_ID, TEST_CAPACITY, TEST_WINDOW_SIZE_SECONDS
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);
        
        assertTrue(stats.getNextRefillTime() > stats.getCurrentTime());
        // Next refill should be approximately window size seconds in the future
        long expectedNextRefill = stats.getCurrentTime() + (TEST_WINDOW_SIZE_SECONDS * 1000);
        long actualNextRefill = stats.getNextRefillTime();
        
        // Allow for small timing differences (within 100ms)
        assertTrue(Math.abs(expectedNextRefill - actualNextRefill) < 100);
    }

    @Test
    void testZeroCapacity() {
        FixedWindowConfig config = new FixedWindowConfig(
            TEST_USER_ID, 0, TEST_WINDOW_SIZE_SECONDS
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);
        assertFalse(stats.isAllowed());
        assertEquals(0, stats.getRemainingTokens());
    }

    @Test
    void testLargeCapacity() {
        FixedWindowConfig config = new FixedWindowConfig(
            TEST_USER_ID, 1000, TEST_WINDOW_SIZE_SECONDS
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);
        assertTrue(stats.isAllowed());
        assertEquals(999, stats.getRemainingTokens());
    }

    @Test
    void testSmallWindowSize() {
        FixedWindowConfig config = new FixedWindowConfig(
            TEST_USER_ID, 2, 1 // 1 second window
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);
        assertTrue(stats.isAllowed());
        assertEquals(1, stats.getRemainingTokens());
    }

    @Test
    void testLargeWindowSize() {
        FixedWindowConfig config = new FixedWindowConfig(
            TEST_USER_ID, 2, 3600 // 1 hour window
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);
        assertTrue(stats.isAllowed());
        assertEquals(1, stats.getRemainingTokens());
        
        // Next refill should be approximately 1 hour in the future
        long expectedNextRefill = stats.getCurrentTime() + (3600 * 1000);
        long actualNextRefill = stats.getNextRefillTime();
        
        // Allow for small timing differences (within 1 second)
        assertTrue(Math.abs(expectedNextRefill - actualNextRefill) < 1000);
    }

    @Test
    void testConcurrentAccess() throws InterruptedException {
        FixedWindowConfig config = new FixedWindowConfig(
            TEST_USER_ID, 100, TEST_WINDOW_SIZE_SECONDS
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
        assertTrue(finalStats.getRemainingTokens() <= TEST_CAPACITY);
    }

    @Test
    void testWindowBoundaryAlignment() {
        FixedWindowConfig config = new FixedWindowConfig(
            TEST_USER_ID, 2, 60 // 60 second window
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);

        // The next refill time should be current time + window size (consistent with other tests)
        long expectedNextRefill = stats.getCurrentTime() + (60 * 1000);

        // Allow for small timing differences
        assertTrue(Math.abs(stats.getNextRefillTime() - expectedNextRefill) < 100);
    }
}
