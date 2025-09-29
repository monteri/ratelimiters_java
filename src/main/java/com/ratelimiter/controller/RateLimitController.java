package com.ratelimiter.controller;

import com.ratelimiter.constants.AppConstants;
import com.ratelimiter.model.dto.*;
import com.ratelimiter.model.request.RateLimitConfigRequest;
import com.ratelimiter.model.response.RateLimitStatsResponse;
import com.ratelimiter.model.response.TokenResponse;
import com.ratelimiter.service.RateLimiterService;
import com.ratelimiter.service.TokenService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequiredArgsConstructor
@Slf4j
public class RateLimitController {
    
    private static final String DEFAULT_USER_ID = AppConstants.DEFAULT_USER_ID;
    private static final int DEFAULT_CAPACITY = AppConstants.DEFAULT_CAPACITY;
    private static final int DEFAULT_REFILL_TOKENS = AppConstants.DEFAULT_REFILL_TOKENS;
    private static final int DEFAULT_REFILL_PERIOD_SECONDS = AppConstants.DEFAULT_REFILL_PERIOD_SECONDS;
    
    private final TokenService tokenService;
    private final RateLimiterService rateLimiterService;
    
    @GetMapping("/")
    public String index(Model model) {
        model.addAttribute("config", new TokenBucketConfig(
                DEFAULT_USER_ID,
                DEFAULT_CAPACITY,
                DEFAULT_REFILL_TOKENS,
                DEFAULT_REFILL_PERIOD_SECONDS
            )
        );
        return "index";
    }
    
    @PostMapping("/generate-token")
    @ResponseBody
    public ResponseEntity<TokenResponse> generateToken(@RequestBody RateLimitConfigRequest request) {
        try {
            RateLimitConfig config = createConfigFromRequest(request);
            String token = tokenService.generateToken(config);
            return ResponseEntity.ok(new TokenResponse(token, AppConstants.TOKEN_GENERATED_SUCCESSFULLY));
        } catch (TokenService.TokenGenerationException e) {
            log.error("Token generation failed for user: {}", request.getUserId(), e);
            return ResponseEntity.badRequest().body(new TokenResponse(null, AppConstants.TOKEN_GENERATION_FAILED + ": " + e.getMessage()));
        } catch (IllegalArgumentException e) {
            log.error("Invalid configuration provided", e);
            return ResponseEntity.badRequest().body(new TokenResponse(null, "Invalid configuration: " + e.getMessage()));
        } catch (Exception e) {
            log.error("Unexpected error generating token", e);
            return ResponseEntity.internalServerError().body(new TokenResponse(null, AppConstants.ERROR_GENERATING_TOKEN + ": " + e.getMessage()));
        }
    }
    
    @PostMapping("/api/request")
    @ResponseBody
    public ResponseEntity<RateLimitStatsResponse> makeRequest(@RequestParam String token) {
        try {
            RateLimitConfig config = tokenService.decodeToken(token);
            RateLimitStats stats = rateLimiterService.checkRateLimit(config);
            RateLimitStatsResponse response = convertToResponse(stats);
            return ResponseEntity.ok(response);
        } catch (TokenService.InvalidTokenException e) {
            log.error("Invalid token provided", e);
            RateLimitStatsResponse errorResponse = new RateLimitStatsResponse();
            errorResponse.setAllowed(false);
            errorResponse.setMessage(AppConstants.INVALID_TOKEN + ": " + e.getMessage());
            return ResponseEntity.badRequest().body(errorResponse);
        } catch (IllegalArgumentException e) {
            log.error("Invalid rate limiter configuration", e);
            RateLimitStatsResponse errorResponse = new RateLimitStatsResponse();
            errorResponse.setAllowed(false);
            errorResponse.setMessage("Invalid configuration: " + e.getMessage());
            return ResponseEntity.badRequest().body(errorResponse);
        } catch (Exception e) {
            log.error("Unexpected error processing request", e);
            RateLimitStatsResponse errorResponse = new RateLimitStatsResponse();
            errorResponse.setAllowed(false);
            errorResponse.setMessage(AppConstants.ERROR_PROCESSING_REQUEST + ": " + e.getMessage());
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }
    
    @PostMapping("/api/stats")
    @ResponseBody
    public ResponseEntity<RateLimitStatsResponse> getStats(@RequestParam String token) {
        try {
            RateLimitConfig config = tokenService.decodeToken(token);
            RateLimitStats stats = rateLimiterService.getStats(config);
            RateLimitStatsResponse response = convertToResponse(stats);
            return ResponseEntity.ok(response);
        } catch (TokenService.InvalidTokenException e) {
            log.error("Invalid token provided for stats", e);
            RateLimitStatsResponse errorResponse = new RateLimitStatsResponse();
            errorResponse.setAllowed(false);
            errorResponse.setMessage(AppConstants.INVALID_TOKEN + ": " + e.getMessage());
            return ResponseEntity.badRequest().body(errorResponse);
        } catch (IllegalArgumentException e) {
            log.error("Invalid rate limiter configuration for stats", e);
            RateLimitStatsResponse errorResponse = new RateLimitStatsResponse();
            errorResponse.setAllowed(false);
            errorResponse.setMessage("Invalid configuration: " + e.getMessage());
            return ResponseEntity.badRequest().body(errorResponse);
        } catch (Exception e) {
            log.error("Unexpected error getting stats", e);
            RateLimitStatsResponse errorResponse = new RateLimitStatsResponse();
            errorResponse.setAllowed(false);
            errorResponse.setMessage(AppConstants.ERROR_GETTING_STATS + ": " + e.getMessage());
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }
    
    private RateLimitConfig createConfigFromRequest(RateLimitConfigRequest request) {
        switch (request.getType()) {
            case TOKEN_BUCKET:
                return new TokenBucketConfig(
                    request.getUserId(),
                    request.getCapacity(),
                    request.getRefillTokens(),
                    request.getRefillPeriodSeconds(),
                    request.getRefillMode()
                );
            case FIXED_WINDOW:
                return new FixedWindowConfig(
                    request.getUserId(),
                    request.getCapacity(),
                    request.getWindowSizeSeconds()
                );
            case SLIDING_WINDOW:
                return new SlidingWindowConfig(
                    request.getUserId(),
                    request.getCapacity(),
                    request.getWindowSizeSeconds(),
                    request.getSegments()
                );
            default:
                throw new IllegalArgumentException(AppConstants.UNSUPPORTED_RATE_LIMIT_TYPE + ": " + request.getType());
        }
    }
    
    private RateLimitStatsResponse convertToResponse(RateLimitStats stats) {
        return new RateLimitStatsResponse(
            stats.getUserId(),
            stats.getRemainingTokens(),
            stats.getAvailableTokens(),
            stats.getNextRefillTime(),
            stats.getCurrentTime(),
            stats.isAllowed(),
            stats.getMessage()
        );
    }
}