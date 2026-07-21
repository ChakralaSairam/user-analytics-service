package com.shield.analytics.api.dto;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        String timestamp,
        int status,
        String error,
        String message,
        String path,
        String traceId) {

    public static ErrorResponse of(int status, String error, String message, String path) {
        return new ErrorResponse(Instant.now().toString(), status, error, message, path, null);
    }

    public static ErrorResponse withTrace(int status, String error, String message, String path, String traceId) {
        return new ErrorResponse(Instant.now().toString(), status, error, message, path, traceId);
    }
}
