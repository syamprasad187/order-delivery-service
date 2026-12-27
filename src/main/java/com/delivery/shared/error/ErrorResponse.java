package com.delivery.shared.error;

import java.util.List;

/** The single error format returned by every endpoint. */
public record ErrorResponse(ErrorBody error) {

    public static ErrorResponse of(String code, String message) {
        return of(code, message, List.of());
    }

    public static ErrorResponse of(String code, String message, List<FieldError> details) {
        return new ErrorResponse(new ErrorBody(code, message, details));
    }

    public record ErrorBody(String code, String message, List<FieldError> details) {
    }

    public record FieldError(String field, String message) {
    }
}
