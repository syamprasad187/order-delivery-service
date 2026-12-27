package com.delivery.order.domain;

import static com.delivery.order.domain.OrderStatus.ACCEPTED;
import static com.delivery.order.domain.OrderStatus.CANCELLED;
import static com.delivery.order.domain.OrderStatus.DELIVERED;
import static com.delivery.order.domain.OrderStatus.PICKED_UP;
import static com.delivery.order.domain.OrderStatus.PLACED;
import static com.delivery.order.domain.OrderStatus.READY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.delivery.shared.error.ApplicationException;
import com.delivery.shared.security.AuthenticatedUser;
import com.delivery.shared.security.Role;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class OrderTest {

    private static final Map<OrderStatus, Set<OrderStatus>> LEGAL_CHANGES = Map.of(
            PLACED, Set.of(ACCEPTED, CANCELLED),
            ACCEPTED, Set.of(READY, CANCELLED),
            READY, Set.of(PICKED_UP, CANCELLED),
            PICKED_UP, Set.of(DELIVERED),
            DELIVERED, Set.of(),
            CANCELLED, Set.of());

    @ParameterizedTest
    @EnumSource
    void onlyTheDocumentedChangesAreLegal(OrderStatus from) {
        for (OrderStatus to : OrderStatus.values()) {
            assertThat(from.canChangeTo(to)).as(from + " to " + to).isEqualTo(LEGAL_CHANGES.get(from).contains(to));
        }
    }

    @Test
    void customerCanCancelOnlyUntilTheFoodIsReady() {
        assertThat(paidOrder(ACCEPTED).changeStatus(CANCELLED, user(Role.CUSTOMER)).status()).isEqualTo(CANCELLED);
        assertFails("CANCELLATION_TOO_LATE", () -> paidOrder(READY).changeStatus(CANCELLED, user(Role.CUSTOMER)));
        assertThat(paidOrder(READY).changeStatus(CANCELLED, user(Role.RESTAURANT)).status()).isEqualTo(CANCELLED);
    }

    @Test
    void eachRoleCanOnlyRequestItsOwnChanges() {
        assertFails("FORBIDDEN", () -> paidOrder(ACCEPTED).changeStatus(READY, user(Role.CUSTOMER)));
        assertFails("FORBIDDEN", () -> paidOrder(READY).changeStatus(PICKED_UP, user(Role.RESTAURANT)));
        assertFails("FORBIDDEN", () -> paidOrder(READY).changeStatus(CANCELLED, user(Role.RIDER)));
    }

    private static void assertFails(String code, Runnable action) {
        assertThatExceptionOfType(ApplicationException.class)
                .isThrownBy(action::run)
                .satisfies(exception -> assertThat(exception.code()).isEqualTo(code));
    }

    private static Order paidOrder(OrderStatus status) {
        return new Order(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), status,
                List.of(new OrderItem("Biryani", 2, new BigDecimal("125.25"))), null,
                Instant.EPOCH, Instant.EPOCH);
    }

    private static AuthenticatedUser user(Role role) {
        return new AuthenticatedUser(UUID.randomUUID(), role);
    }
}
