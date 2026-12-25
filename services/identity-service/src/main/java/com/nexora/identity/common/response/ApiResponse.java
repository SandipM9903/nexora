
package com.nexora.identity.common.response;

import java.time.Instant;
import java.util.List;

public class ApiResponse<T> {

    private final boolean success;
    private final String message;
    private final T data;
    private final Instant timestamp;
    private final List<ApiError> errors;

    public ApiResponse(
            boolean success,
            String message,
            T data,
            Instant timestamp,
            List<ApiError> errors
    ) {
        this.success = success;
        this.message = message;
        this.data = data;
        this.timestamp = timestamp;
        this.errors = errors;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getMessage() {
        return message;
    }

    public T getData() {
        return data;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public List<ApiError> getErrors() {
        return errors;
    }
}
