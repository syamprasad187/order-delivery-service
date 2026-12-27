package com.delivery.shared.security;

import com.delivery.shared.error.CommonErrors;
import com.delivery.shared.error.ErrorResponseWriter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/** Reports failures raised by the security filters in the common error format. */
@Component
class SecurityErrorWriter implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final ErrorResponseWriter errorResponseWriter;

    SecurityErrorWriter(ErrorResponseWriter errorResponseWriter) {
        this.errorResponseWriter = errorResponseWriter;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
            throws IOException {
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        errorResponseWriter.write(response, HttpStatus.UNAUTHORIZED, CommonErrors.UNAUTHENTICATED);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException exception)
            throws IOException {
        errorResponseWriter.write(response, HttpStatus.FORBIDDEN, CommonErrors.FORBIDDEN);
    }
}
