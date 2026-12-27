package com.delivery.shared.error;

import com.delivery.shared.error.ErrorResponse.FieldError;
import java.util.Comparator;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler
    ResponseEntity<ErrorResponse> handleApplicationException(ApplicationException exception) {
        return json(statusOf(exception.category()))
                .body(ErrorResponse.of(exception.code(), exception.getMessage()));
    }

    @ExceptionHandler
    ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException exception) {
        return json(HttpStatus.FORBIDDEN).body(CommonErrors.FORBIDDEN);
    }

    @ExceptionHandler
    ResponseEntity<ErrorResponse> handleUnexpected(Exception exception) {
        log.error("Unhandled exception", exception);
        return json(HttpStatus.INTERNAL_SERVER_ERROR).body(CommonErrors.INTERNAL_ERROR);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldError> details = exception.getFieldErrors().stream()
                .map(error -> new FieldError(SnakeCase.of(error.getField()), error.getDefaultMessage()))
                .sorted(Comparator.comparing(FieldError::field).thenComparing(FieldError::message))
                .toList();
        return json(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.of("VALIDATION_FAILED", "The request is not valid", details));
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return json(HttpStatus.BAD_REQUEST)
                .body(ErrorResponse.of(
                        "MALFORMED_REQUEST", "The request body is missing or is not valid JSON for this endpoint"));
    }

    /** Gives every remaining framework error, such as 404 or 405, the common format. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception exception, @Nullable Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (status.is5xxServerError()) {
            log.error("Request failed", exception);
            return json(status).headers(headers).body(CommonErrors.INTERNAL_ERROR);
        }
        HttpStatus known = HttpStatus.valueOf(status.value());
        return json(status).headers(headers)
                .body(ErrorResponse.of(known.name(), known.getReasonPhrase()));
    }

    /** Errors are always JSON, even for clients that asked for an event stream. */
    private static ResponseEntity.BodyBuilder json(HttpStatusCode status) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON);
    }

    private static HttpStatus statusOf(ErrorCategory category) {
        return switch (category) {
            case INVALID -> HttpStatus.BAD_REQUEST;
            case UNAUTHENTICATED -> HttpStatus.UNAUTHORIZED;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CONFLICT -> HttpStatus.CONFLICT;
            case TOO_MANY_REQUESTS -> HttpStatus.TOO_MANY_REQUESTS;
        };
    }
}
