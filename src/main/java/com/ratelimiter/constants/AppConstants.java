package com.ratelimiter.constants;

/**
 * Application-wide constants for the Rate Limiter service.
 * This class contains all the constant values used across the application.
 */
public final class AppConstants {

    private AppConstants() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }
    
    // HTTP Headers
    public static final String RATE_LIMIT_TOKEN_HEADER = "X-Rate-Limit-Token";
    public static final String RATE_LIMIT_REMAINING_HEADER = "X-Rate-Limit-Remaining";
    public static final String RATE_LIMIT_RESET_HEADER = "X-Rate-Limit-Reset";
    
    // Error Messages
    public static final String RATE_LIMIT_TOKEN_REQUIRED = "Rate limit token required";
    public static final String RATE_LIMIT_EXCEEDED = "Rate limit exceeded";
    public static final String RATE_LIMIT_PROCESSING_FAILED = "Rate limit processing failed";
    public static final String INVALID_TOKEN_FORMAT = "Invalid token format";
    public static final String INVALID_TOKEN = "Invalid token";
    public static final String TOKEN_GENERATION_FAILED = "Failed to generate token";
    public static final String UNSUPPORTED_RATE_LIMIT_TYPE = "Unsupported rate limit type";
    public static final String NO_RATE_LIMITER_FOUND = "No rate limiter implementation found for type";
    
    // Success Messages
    public static final String TOKEN_GENERATED_SUCCESSFULLY = "Token generated successfully";
    
    // Default Values
    public static final String DEFAULT_USER_ID = "user123";
    public static final int DEFAULT_CAPACITY = 10;
    public static final int DEFAULT_REFILL_TOKENS = 5;
    public static final int DEFAULT_REFILL_PERIOD_SECONDS = 10;
    
    // Rate Limiter Configuration
    public static final int TOKENS_TO_CONSUME = 1;
    public static final long NANOSECONDS_PER_MILLISECOND = 1_000_000;
    
    // HTTP Status Messages
    public static final String ERROR_PROCESSING_REQUEST = "Error processing request";
    public static final String ERROR_GETTING_STATS = "Error getting stats";
    public static final String ERROR_GENERATING_TOKEN = "Error generating token";
}
