package com.delivery.shared.error;

public final class CommonErrors {

    public static final ErrorResponse UNAUTHENTICATED =
            ErrorResponse.of("UNAUTHENTICATED", "A valid access token is required");
    public static final ErrorResponse FORBIDDEN =
            ErrorResponse.of("FORBIDDEN", "You are not allowed to do this");
    public static final ErrorResponse INTERNAL_ERROR =
            ErrorResponse.of("INTERNAL_ERROR", "Something went wrong on our side");

    private CommonErrors() {
    }
}
