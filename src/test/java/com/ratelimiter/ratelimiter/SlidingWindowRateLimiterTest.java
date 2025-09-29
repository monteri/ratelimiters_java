package com.ratelimiter.ratelimiter;

import com.ratelimiter.model.dto.RateLimitConfig;
import com.ratelimiter.model.dto.RateLimitStats;
import com.ratelimiter.model.dto.SlidingWindowConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class SlidingWindowRateLimiterTest {

    private SlidingWindowRateLimiter rateLimiter;
    private static final String TEST_USER_ID = "testUser";
    private static final int TEST_CAPACITY = 5;
    private static final long TEST_WINDOW_SIZE_SECONDS = 60;
    private static final int TEST_SEGMENTS = 10;

    @BeforeEach
    void setUp() {
        rateLimiter = new SlidingWindowRateLimiter();
    }

    @Test
    void testGetSupportedType() {
        assertEquals(RateLimitConfig.RateLimitType.SLIDING_WINDOW, rateLimiter.getSupportedType());
    }

    @Test
    void testCheckRateLimitWithValidConfig() {
        SlidingWindowConfig config = new SlidingWindowConfig(
            TEST_USER_ID, TEST_CAPACITY, TEST_WINDOW_SIZE_SECONDS, TEST_SEGMENTS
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
        RateLimitConfig invalidConfig = new SlidingWindowConfig("user", 5, 60, 10) {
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
        SlidingWindowConfig config = new SlidingWindowConfig(
            TEST_USER_ID, 2, TEST_WINDOW_SIZE_SECONDS, TEST_SEGMENTS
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
    void testCheckRateLimitCapacityOne() {
        SlidingWindowConfig config = new SlidingWindowConfig(
            TEST_USER_ID, 1, TEST_WINDOW_SIZE_SECONDS, TEST_SEGMENTS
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
        SlidingWindowConfig config = new SlidingWindowConfig(
            TEST_USER_ID, TEST_CAPACITY, TEST_WINDOW_SIZE_SECONDS, TEST_SEGMENTS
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
        SlidingWindowConfig config = new SlidingWindowConfig(
            "nonExistentUser", TEST_CAPACITY, TEST_WINDOW_SIZE_SECONDS, TEST_SEGMENTS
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
        RateLimitConfig invalidConfig = new SlidingWindowConfig("user", 5, 60, 10) {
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
        SlidingWindowConfig config1 = new SlidingWindowConfig(
            "user1", 3, TEST_WINDOW_SIZE_SECONDS, TEST_SEGMENTS
        );
        SlidingWindowConfig config2 = new SlidingWindowConfig(
            "user2", 5, TEST_WINDOW_SIZE_SECONDS, TEST_SEGMENTS
        );

        RateLimitStats stats1 = rateLimiter.checkRateLimit(config1);
        RateLimitStats stats2 = rateLimiter.checkRateLimit(config2);

        assertTrue(stats1.isAllowed());
        assertEquals(2, stats1.getRemainingTokens());

        assertTrue(stats2.isAllowed());
        assertEquals(4, stats2.getRemainingTokens());
    }

    @Test
    void testDefaultSegments() {
        SlidingWindowConfig config = new SlidingWindowConfig(
            TEST_USER_ID, TEST_CAPACITY, TEST_WINDOW_SIZE_SECONDS
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);
        assertTrue(stats.isAllowed());
        assertEquals(TEST_CAPACITY - 1, stats.getRemainingTokens());
    }

    @Test
    void testWindowSliding() throws InterruptedException {
        SlidingWindowConfig config = new SlidingWindowConfig(
            TEST_USER_ID, 2, 1, 2 // 1 second window, 2 segments (500ms each)
        );

        // Exhaust the capacity
        RateLimitStats stats1 = rateLimiter.checkRateLimit(config);
        assertTrue(stats1.isAllowed());

        RateLimitStats stats2 = rateLimiter.checkRateLimit(config);
        assertTrue(stats2.isAllowed());

        RateLimitStats stats3 = rateLimiter.checkRateLimit(config);
        assertFalse(stats3.isAllowed());

        // Wait for first segment to slide out (500ms + buffer)
        Thread.sleep(600);

        // Should be allowed again as first segment slides out
        RateLimitStats stats4 = rateLimiter.checkRateLimit(config);
        assertTrue(stats4.isAllowed());
    }

    @Test
    void testNextRefillTimeCalculation() {
        SlidingWindowConfig config = new SlidingWindowConfig(
            TEST_USER_ID, 1, 2, 2 // 2 second window, 2 segments
        );

        // Exhaust capacity
        rateLimiter.checkRateLimit(config);

        RateLimitStats stats = rateLimiter.getStats(config);
        assertFalse(stats.isAllowed());
        
        // Next refill time should be when the oldest segment slides out
        assertTrue(stats.getNextRefillTime() > stats.getCurrentTime());
    }

    @Test
    void testZeroCapacity() {
        SlidingWindowConfig config = new SlidingWindowConfig(
            TEST_USER_ID, 0, TEST_WINDOW_SIZE_SECONDS, TEST_SEGMENTS
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);
        assertFalse(stats.isAllowed());
        assertEquals(0, stats.getRemainingTokens());
    }

    @Test
    void testLargeCapacity() {
        SlidingWindowConfig config = new SlidingWindowConfig(
            TEST_USER_ID, 1000, TEST_WINDOW_SIZE_SECONDS, TEST_SEGMENTS
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);
        assertTrue(stats.isAllowed());
        assertEquals(999, stats.getRemainingTokens());
    }

    @Test
    void testSmallWindowSize() {
        SlidingWindowConfig config = new SlidingWindowConfig(
            TEST_USER_ID, 2, 1, 2 // 1 second window
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);
        assertTrue(stats.isAllowed());
        assertEquals(1, stats.getRemainingTokens());
    }

    @Test
    void testLargeWindowSize() {
        SlidingWindowConfig config = new SlidingWindowConfig(
            TEST_USER_ID, 2, 3600, 10 // 1 hour window
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);
        assertTrue(stats.isAllowed());
        assertEquals(1, stats.getRemainingTokens());
    }

    @Test
    void testFewSegments() {
        SlidingWindowConfig config = new SlidingWindowConfig(
            TEST_USER_ID, 3, 6, 2 // 6 second window, 2 segments (3 seconds each)
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);
        assertTrue(stats.isAllowed());
        assertEquals(2, stats.getRemainingTokens());
    }

    @Test
    void testManySegments() {
        SlidingWindowConfig config = new SlidingWindowConfig(
            TEST_USER_ID, 3, 60, 60 // 60 second window, 60 segments (1 second each)
        );

        RateLimitStats stats = rateLimiter.checkRateLimit(config);
        assertTrue(stats.isAllowed());
        assertEquals(2, stats.getRemainingTokens());
    }

    @Test
    void testConcurrentAccess() throws InterruptedException {
        SlidingWindowConfig config = new SlidingWindowConfig(
            TEST_USER_ID, 100, TEST_WINDOW_SIZE_SECONDS, TEST_SEGMENTS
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
    void testSegmentRollover() throws InterruptedException {
        SlidingWindowConfig config = new SlidingWindowConfig(
            TEST_USER_ID, 2, 2, 2 // 2 second window, 2 segments (1 second each)
        );

        // Make requests to fill both segments
        rateLimiter.checkRateLimit(config);
        rateLimiter.checkRateLimit(config);

        // Third request should be blocked
        RateLimitStats stats1 = rateLimiter.checkRateLimit(config);
        assertFalse(stats1.isAllowed());

        // Wait for first segment to roll over
        Thread.sleep(1100);

        // Should be allowed again
        RateLimitStats stats2 = rateLimiter.checkRateLimit(config);
        assertTrue(stats2.isAllowed());
    }

    @Test
    void testAccurateRateLimiting() throws InterruptedException {
        SlidingWindowConfig config = new SlidingWindowConfig(
            TEST_USER_ID, 3, 3, 3 // 3 second window, 3 segments (1 second each)
        );

        // Make 3 requests quickly
        for (int i = 0; i < 3; i++) {
            RateLimitStats stats = rateLimiter.checkRateLimit(config);
            assertTrue(stats.isAllowed());
        }

        // Fourth request should be blocked
        RateLimitStats stats1 = rateLimiter.checkRateLimit(config);
        assertFalse(stats1.isAllowed());

        // Wait 1 second for first segment to slide out
        Thread.sleep(1100);

        // Should be allowed again
        RateLimitStats stats2 = rateLimiter.checkRateLimit(config);
        assertTrue(stats2.isAllowed());
    }

    @Test
    void testNextRefillTimeWithNoRequests() {
        SlidingWindowConfig config = new SlidingWindowConfig(
            TEST_USER_ID, TEST_CAPACITY, TEST_WINDOW_SIZE_SECONDS, TEST_SEGMENTS
        );

        RateLimitStats stats = rateLimiter.getStats(config);
        assertTrue(stats.isAllowed());
        // When no requests are made, next refill time should be current time
        assertTrue(stats.getNextRefillTime() <= stats.getCurrentTime() + 100);
    }
}
