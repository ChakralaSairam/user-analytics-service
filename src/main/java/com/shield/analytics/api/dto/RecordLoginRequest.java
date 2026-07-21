package com.shield.analytics.api.dto;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;

public record RecordLoginRequest(
        @NotBlank String userId,
        Instant loginTime) {
}
