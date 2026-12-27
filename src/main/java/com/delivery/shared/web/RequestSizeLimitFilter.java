package com.delivery.shared.web;

import com.delivery.shared.error.ErrorResponse;
import com.delivery.shared.error.ErrorResponseWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Stops oversized bodies before they fill the memory. */
@Component
class RequestSizeLimitFilter extends OncePerRequestFilter {

    static final int MAX_BYTES = 64 * 1024;

    private static final ErrorResponse TOO_LARGE = ErrorResponse.of(
            "PAYLOAD_TOO_LARGE", "The request body must not be larger than " + MAX_BYTES + " bytes");

    private final ErrorResponseWriter errorResponseWriter;

    RequestSizeLimitFilter(ErrorResponseWriter errorResponseWriter) {
        this.errorResponseWriter = errorResponseWriter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long announcedLength = request.getContentLengthLong();
        if (announcedLength > MAX_BYTES) {
            errorResponseWriter.write(response, HttpStatus.CONTENT_TOO_LARGE, TOO_LARGE);
            return;
        }
        if (announcedLength >= 0) {
            chain.doFilter(request, response);
            return;
        }
        // A chunked body does not announce its length, so it is measured while reading.
        byte[] body = request.getInputStream().readNBytes(MAX_BYTES + 1);
        if (body.length > MAX_BYTES) {
            errorResponseWriter.write(response, HttpStatus.CONTENT_TOO_LARGE, TOO_LARGE);
            return;
        }
        chain.doFilter(new BufferedRequest(request, body), response);
    }

    private static final class BufferedRequest extends HttpServletRequestWrapper {

        private final BufferedBody body;

        private BufferedRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = new BufferedBody(body);
        }

        @Override
        public ServletInputStream getInputStream() {
            return body;
        }
    }

    private static final class BufferedBody extends ServletInputStream {

        private final ByteArrayInputStream content;

        private BufferedBody(byte[] content) {
            this.content = new ByteArrayInputStream(content);
        }

        @Override
        public int read() {
            return content.read();
        }

        @Override
        public boolean isFinished() {
            return content.available() == 0;
        }

        @Override
        public boolean isReady() {
            return true;
        }

        @Override
        public void setReadListener(ReadListener listener) {
            throw new UnsupportedOperationException("The body is read synchronously");
        }
    }
}
