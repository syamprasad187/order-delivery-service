package com.delivery.tracking.web;

import com.delivery.shared.security.AuthenticatedUser;
import com.delivery.tracking.application.TrackingService;
import com.delivery.tracking.application.TrackingUpdate;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Duration;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@Tag(name = "Tracking")
class TrackingController {

    private static final Duration LONGEST_STREAM = Duration.ofMinutes(30);

    private final TrackingService trackingService;

    TrackingController(TrackingService trackingService) {
        this.trackingService = trackingService;
    }

    @GetMapping("/api/orders/{id}/track")
    @Operation(
            summary = "Follow an order live",
            description = "A stream of Server-Sent Events. Each event holds the full current state. One is sent at "
                    + "once, on every status change, on every rider position, and at least every 15 seconds. The stream ends "
                    + "when the order is delivered or cancelled. Browsers may send the token as ?access_token=.")
    @ApiResponse(responseCode = "200", content = @Content(
            mediaType = MediaType.TEXT_EVENT_STREAM_VALUE, schema = @Schema(implementation = TrackingUpdate.class)))
    ResponseEntity<SseEmitter> track(
            @PathVariable UUID id,
            @Parameter(hidden = true) @RequestHeader(name = "Last-Event-ID", required = false) String lastEventId,
            @AuthenticationPrincipal AuthenticatedUser user) {
        if (SseTrackingClient.LAST_EVENT_ID.equals(lastEventId)) {
            // This status is the only one that stops a browser from reconnecting.
            return ResponseEntity.noContent().build();
        }
        SseEmitter emitter = new SseEmitter(LONGEST_STREAM.toMillis());
        Runnable unsubscribe = trackingService.subscribe(id, user, new SseTrackingClient(emitter));
        emitter.onCompletion(unsubscribe);
        emitter.onTimeout(emitter::complete);
        // Stops proxies from holding events back.
        return ResponseEntity.ok().header("X-Accel-Buffering", "no").body(emitter);
    }
}
