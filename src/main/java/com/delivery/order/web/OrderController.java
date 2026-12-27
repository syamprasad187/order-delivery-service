package com.delivery.order.web;

import com.delivery.order.application.OrderLifecycleService;
import com.delivery.order.application.OrderService;
import com.delivery.order.application.PlacedOrder;
import com.delivery.shared.error.ApplicationException;
import com.delivery.shared.error.ErrorCategory;
import com.delivery.shared.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
@Tag(name = "Orders")
class OrderController {

    private static final int MAX_KEY_LENGTH = 255;

    private final OrderService orderService;
    private final OrderLifecycleService lifecycleService;

    OrderController(OrderService orderService, OrderLifecycleService lifecycleService) {
        this.orderService = orderService;
        this.lifecycleService = lifecycleService;
    }

    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(
            summary = "Place an order",
            description = "Returns 201 for a new order, or 200 with the original order when the key was already used.")
    ResponseEntity<OrderResponse> place(
            @Parameter(required = true, description = "Unique per order. Send the same value when retrying.")
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        requireValidKey(idempotencyKey);
        PlacedOrder placed = orderService.place(user.id(), idempotencyKey, request.toNewOrder());
        return ResponseEntity.status(placed.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(OrderResponse.from(placed.order()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Show an order to its customer, restaurant, rider or an admin")
    OrderResponse get(@PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser user) {
        return OrderResponse.from(orderService.get(id, user));
    }

    @PostMapping("/{id}/status")
    @Operation(
            summary = "Move an order to its next status",
            description = "PLACED → ACCEPTED (after payment) → READY → PICKED_UP → DELIVERED. "
                    + "Orders can be CANCELLED until pickup, and by the customer only until READY.")
    OrderResponse changeStatus(
            @PathVariable UUID id,
            @Valid @RequestBody ChangeStatusRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return OrderResponse.from(lifecycleService.changeStatus(id, request.status(), user));
    }

    private static void requireValidKey(String key) {
        if (key == null || key.isBlank() || key.length() > MAX_KEY_LENGTH) {
            throw new ApplicationException(
                    ErrorCategory.INVALID,
                    "IDEMPOTENCY_KEY_REQUIRED",
                    "Send an Idempotency-Key header of 1 to " + MAX_KEY_LENGTH + " characters");
        }
    }
}
