package com.ratelimiter.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/protected")
public class ProtectedController {
    
    @GetMapping("/data")
    public ResponseEntity<Map<String, Object>> getProtectedData() {
        Map<String, Object> response = new HashMap<>();
        response.put("message", "This is protected data");
        response.put("timestamp", LocalDateTime.now());
        response.put("data", "Sensitive information here");
        
        return ResponseEntity.ok(response);
    }
}

