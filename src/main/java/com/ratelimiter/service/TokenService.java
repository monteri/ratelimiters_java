package com.ratelimiter.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ratelimiter.constants.AppConstants;
import com.ratelimiter.model.dto.RateLimitConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Base64;

@Service
@Slf4j
public class TokenService {
    
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    public String generateToken(RateLimitConfig config) {
        try {
            String json = objectMapper.writeValueAsString(config);
            return Base64.getEncoder().encodeToString(json.getBytes());
        } catch (JsonProcessingException e) {
            log.error("Error generating token for user: {}", config.getUserId(), e);
            throw new TokenGenerationException(AppConstants.TOKEN_GENERATION_FAILED + " for user: " + config.getUserId(), e);
        }
    }
    
    public RateLimitConfig decodeToken(String token) {
        try {
            byte[] decodedBytes = Base64.getDecoder().decode(token);
            String json = new String(decodedBytes);
            return objectMapper.readValue(json, RateLimitConfig.class);
        } catch (IllegalArgumentException e) {
            log.error("Invalid Base64 token format", e);
            throw new InvalidTokenException(AppConstants.INVALID_TOKEN_FORMAT, e);
        } catch (Exception e) {
            log.error("Error decoding token", e);
            throw new InvalidTokenException(AppConstants.INVALID_TOKEN, e);
        }
    }

    public static class TokenGenerationException extends RuntimeException {
        public TokenGenerationException(String message, Throwable cause) {
            super(message, cause);
        }
    }
    
    public static class InvalidTokenException extends RuntimeException {
        public InvalidTokenException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}