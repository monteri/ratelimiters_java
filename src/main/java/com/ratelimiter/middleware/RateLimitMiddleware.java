package com.ratelimiter.middleware;

import com.ratelimiter.constants.AppConstants;
import com.ratelimiter.model.dto.RateLimitConfig;
import com.ratelimiter.model.dto.RateLimitStats;
import com.ratelimiter.service.RateLimiterService;
import com.ratelimiter.service.TokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
@Slf4j
public class RateLimitMiddleware implements HandlerInterceptor {
    
    private final TokenService tokenService;
    private final RateLimiterService rateLimiterService;
    
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String token = request.getHeader(AppConstants.RATE_LIMIT_TOKEN_HEADER);
        
        if (token == null) {
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            response.getWriter().write("{\"error\": \"" + AppConstants.RATE_LIMIT_TOKEN_REQUIRED + "\"}");
            return false;
        }
        
        try {
            RateLimitConfig config = tokenService.decodeToken(token);
            RateLimitStats stats = rateLimiterService.checkRateLimit(config);
            
            if (!stats.isAllowed()) {
                response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
                response.setHeader(AppConstants.RATE_LIMIT_REMAINING_HEADER, String.valueOf(stats.getRemainingTokens()));
                response.setHeader(AppConstants.RATE_LIMIT_RESET_HEADER, String.valueOf(stats.getNextRefillTime()));
                response.getWriter().write("{\"error\": \"" + AppConstants.RATE_LIMIT_EXCEEDED + "\", \"remaining\": " + stats.getRemainingTokens() + "}");
                return false;
            }
            
            response.setHeader(AppConstants.RATE_LIMIT_REMAINING_HEADER, String.valueOf(stats.getRemainingTokens()));
            response.setHeader(AppConstants.RATE_LIMIT_RESET_HEADER, String.valueOf(stats.getNextRefillTime()));
            
            return true;
            
        } catch (TokenService.InvalidTokenException e) {
            log.error("Invalid token in middleware", e);
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            response.getWriter().write("{\"error\": \"" + AppConstants.INVALID_TOKEN + "\"}");
            return false;
        } catch (IllegalArgumentException e) {
            log.error("Invalid rate limiter configuration in middleware", e);
            response.setStatus(HttpStatus.BAD_REQUEST.value());
            response.getWriter().write("{\"error\": \"Invalid configuration\"}");
            return false;
        } catch (Exception e) {
            log.error("Unexpected error in rate limit middleware", e);
            response.setStatus(HttpStatus.INTERNAL_SERVER_ERROR.value());
            response.getWriter().write("{\"error\": \"" + AppConstants.RATE_LIMIT_PROCESSING_FAILED + "\"}");
            return false;
        }
    }
}

