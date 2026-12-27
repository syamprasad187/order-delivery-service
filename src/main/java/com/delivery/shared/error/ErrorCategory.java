package com.delivery.shared.error;

/** The kind of failure, independent of how it is reported to the client. */
public enum ErrorCategory {
    INVALID,
    UNAUTHENTICATED,
    FORBIDDEN,
    NOT_FOUND,
    CONFLICT,
    TOO_MANY_REQUESTS
}
