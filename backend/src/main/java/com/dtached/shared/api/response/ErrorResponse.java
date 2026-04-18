package com.dtached.shared.api.response;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Standard error response format for all API errors.
 * Controllers should throw exceptions and let GlobalExceptionHandler
 * format them, rather than manually building Map responses.
 */
public record ErrorResponse(
    String timestamp,
    int status,
    String error,
    String message,
    Map<String, String> fields
) {
    public ErrorResponse(int status, String error, String message) {
        this(LocalDateTime.now().toString(), status, error, message, null);
    }

    public ErrorResponse(int status, String error, String message, Map<String, String> fields) {
        this(LocalDateTime.now().toString(), status, error, message, fields);
    }
}
