package com.delivery.shared.error;

/** An expected failure whose code and message are safe to show to the client. */
public class ApplicationException extends RuntimeException {

    private final ErrorCategory category;
    private final String code;

    public ApplicationException(ErrorCategory category, String code, String message) {
        super(message);
        this.category = category;
        this.code = code;
    }

    public ErrorCategory category() {
        return category;
    }

    public String code() {
        return code;
    }
}
