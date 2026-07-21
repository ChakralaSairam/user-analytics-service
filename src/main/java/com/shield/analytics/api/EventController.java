package com.shield.analytics.api;

import java.time.Instant;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.shield.analytics.api.dto.RecordLoginRequest;
import com.shield.analytics.error.InvalidRequestException;
import com.shield.analytics.service.AnalyticsService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/events")
public class EventController {

    private final AnalyticsService service;

    public EventController(AnalyticsService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<Void> recordLogin(@Valid @RequestBody RecordLoginRequest request) {
        UUID userId = parseUserId(request.userId());
        Instant loginTime = request.loginTime() != null ? request.loginTime() : Instant.now();
        service.recordLogin(userId, loginTime);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    private static UUID parseUserId(String userId) {
        try {
            return UUID.fromString(userId.trim());
        } catch (IllegalArgumentException e) {
            throw new InvalidRequestException("'userId' must be a valid UUID: " + userId, e);
        }
    }
}
