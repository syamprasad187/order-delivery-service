package com.delivery.order.web;

import com.delivery.order.application.NewOrder;
import com.delivery.order.domain.OrderItem;
import com.delivery.shared.geo.GeoPoint;
import com.delivery.shared.validation.PlainText;
import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record CreateOrderRequest(
        @NotNull UUID restaurantId,
        @NotEmpty @Size(max = 50) List<@NotNull @Valid Item> items,
        @Nullable @Valid GeoPoint deliveryLocation) {

    NewOrder toNewOrder() {
        return new NewOrder(restaurantId, items.stream().map(Item::toOrderItem).toList(), deliveryLocation);
    }

    record Item(
            @NotBlank @Size(max = 100) @PlainText String name,
            @NotNull @Min(1) @Max(100) @JsonAlias("qty") Integer quantity,
            @NotNull @Positive @Digits(integer = 6, fraction = 2) BigDecimal price) {

        private OrderItem toOrderItem() {
            return new OrderItem(name, quantity, price);
        }
    }
}
