package com.delivery.order.infrastructure;

import com.delivery.order.domain.Order;
import com.delivery.order.domain.OrderItem;
import com.delivery.order.domain.OrderRepository;
import com.delivery.order.domain.OrderStatus;
import com.delivery.shared.geo.GeoPoint;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcOrderRepository implements OrderRepository {

    private static final String SELECT = """
            SELECT id, customer_id, restaurant_id, rider_id, status, delivery_lat, delivery_lng, paid_at, created_at
            FROM orders
            """;

    private final JdbcTemplate jdbcTemplate;

    JdbcOrderRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean insertIfKeyIsUnused(Order order, String idempotencyKey) {
        GeoPoint destination = order.deliveryLocation();
        int inserted = jdbcTemplate.update("""
                INSERT INTO orders (id, customer_id, restaurant_id, status, delivery_lat, delivery_lng,
                                    idempotency_key, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (customer_id, idempotency_key) DO NOTHING
                """,
                order.id(),
                order.customerId(),
                order.restaurantId(),
                order.status().name(),
                destination == null ? null : destination.lat(),
                destination == null ? null : destination.lng(),
                idempotencyKey,
                Timestamp.from(order.createdAt()));
        if (inserted == 0) {
            return false;
        }
        insertItems(order);
        return true;
    }

    @Override
    public Optional<Order> findByIdempotencyKey(UUID customerId, String idempotencyKey) {
        return findOne("WHERE customer_id = ? AND idempotency_key = ?", customerId, idempotencyKey);
    }

    @Override
    public Optional<Order> findById(UUID id) {
        return findOne("WHERE id = ?", id);
    }

    @Override
    public Optional<Order> findByIdForUpdate(UUID id) {
        return findOne("WHERE id = ? FOR UPDATE", id);
    }

    @Override
    public void update(Order order) {
        jdbcTemplate.update(
                "UPDATE orders SET status = ?, rider_id = ?, paid_at = ? WHERE id = ?",
                order.status().name(),
                order.riderId(),
                order.paidAt() == null ? null : Timestamp.from(order.paidAt()),
                order.id());
    }

    @Override
    public void recordStatus(Order order, @Nullable UUID changedBy, Instant changedAt) {
        jdbcTemplate.update(
                "INSERT INTO order_status_history (order_id, status, changed_by, changed_at) VALUES (?, ?, ?, ?)",
                order.id(), order.status().name(), changedBy, Timestamp.from(changedAt));
    }

    private void insertItems(Order order) {
        List<OrderItem> items = order.items();
        jdbcTemplate.batchUpdate(
                "INSERT INTO order_items (order_id, position, name, quantity, price) VALUES (?, ?, ?, ?, ?)",
                IntStream.range(0, items.size())
                        .mapToObj(position -> {
                            OrderItem item = items.get(position);
                            return new Object[] {order.id(), position, item.name(), item.quantity(), item.price()};
                        })
                        .toList());
    }

    private Optional<Order> findOne(String condition, Object... parameters) {
        return jdbcTemplate.query(SELECT + condition, this::toOrder, parameters).stream().findFirst();
    }

    private Order toOrder(ResultSet row, int rowNumber) throws SQLException {
        UUID id = row.getObject("id", UUID.class);
        Double lat = row.getObject("delivery_lat", Double.class);
        Double lng = row.getObject("delivery_lng", Double.class);
        Timestamp paidAt = row.getTimestamp("paid_at");
        return new Order(
                id,
                row.getObject("customer_id", UUID.class),
                row.getObject("restaurant_id", UUID.class),
                row.getObject("rider_id", UUID.class),
                OrderStatus.valueOf(row.getString("status")),
                findItems(id),
                lat == null ? null : new GeoPoint(lat, lng),
                paidAt == null ? null : paidAt.toInstant(),
                row.getTimestamp("created_at").toInstant());
    }

    private List<OrderItem> findItems(UUID orderId) {
        return jdbcTemplate.query(
                "SELECT name, quantity, price FROM order_items WHERE order_id = ? ORDER BY position",
                (row, rowNumber) -> new OrderItem(
                        row.getString("name"), row.getInt("quantity"), row.getBigDecimal("price")),
                orderId);
    }
}
