package com.delivery.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.delivery.TestcontainersConfiguration;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublisher;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

/** Uses a real server, because chunked requests do not exist in the simulated one. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class RequestSizeLimitTest {

    private static final byte[] LOGIN =
            "{\"email\": \"customer@demo.test\", \"password\": \"demo-password\"}".getBytes();

    @LocalServerPort
    private int port;

    @Test
    void oversizedBodiesAreRejectedWithAndWithoutAnAnnouncedLength() throws Exception {
        byte[] oversized = new byte[RequestSizeLimitFilter.MAX_BYTES + 1];

        for (BodyPublisher body : new BodyPublisher[] {BodyPublishers.ofByteArray(oversized), chunked(oversized)}) {
            HttpResponse<String> response = post("/api/payments/webhook", body);
            assertThat(response.statusCode()).isEqualTo(413);
            assertThat(response.body()).contains("PAYLOAD_TOO_LARGE");
        }
    }

    @Test
    void ordinaryChunkedRequestsStillWork() throws Exception {
        assertThat(post("/api/auth/login", chunked(LOGIN)).statusCode()).isEqualTo(200);
    }

    private static BodyPublisher chunked(byte[] body) {
        return BodyPublishers.ofInputStream(() -> new ByteArrayInputStream(body));
    }

    private HttpResponse<String> post(String path, BodyPublisher body) throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .version(HttpClient.Version.HTTP_1_1)
                    .header("Content-Type", "application/json")
                    .POST(body)
                    .build();
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }
}
