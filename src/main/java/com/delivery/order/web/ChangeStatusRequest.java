package com.delivery.order.web;

import com.delivery.order.domain.OrderStatus;
import jakarta.validation.constraints.NotNull;

record ChangeStatusRequest(@NotNull OrderStatus status) {
}
