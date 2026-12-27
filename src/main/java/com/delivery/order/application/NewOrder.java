package com.delivery.order.application;

import com.delivery.order.domain.OrderItem;
import com.delivery.shared.geo.GeoPoint;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record NewOrder(UUID restaurantId, List<OrderItem> items, @Nullable GeoPoint deliveryLocation) {
}
