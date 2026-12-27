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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcOrderRepository implements OrderRepository {

    /** Loads an order with its items in one query. Every order has at least one item. */
    private static final String SELECT = """
            SELECT orders.id, customer_id, restaurant_id, rider_id, status, delivery_lat, delivery_lng, paid_at,
                   created_at, name, quantity, price
            FROM orders JOIN order_items ON order_id = orders.id
            WHERE %s
            ORDER BY position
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
        return findOne(SELECT.formatted("customer_id = ? AND idempotency_key = ?"), customerId, idempotencyKey);
    }

    @Override
    public Optional<Order> findById(UUID id) {
        return findOne(SELECT.formatted("orders.id = ?"), id);
    }

    @Override
    public List<UUID> findRecentIds(UUID customerId, int limit) {
        return jdbcTemplate.queryForList(
                "SELECT id FROM orders WHERE customer_id = ? ORDER BY created_at DESC LIMIT ?",
                UUID.class, customerId, limit);
    }

    @Override
    public List<UUID> findOldestInProgressIds(int limit) {
        return jdbcTemplate.queryForList("""
                SELECT id FROM orders WHERE status IN ('ACCEPTED', 'READY', 'PICKED_UP') ORDER BY created_at LIMIT ?
                """, UUID.class, limit);
    }

    @Override
    public Optional<Order> findByIdForUpdate(UUID id) {
        return findOne(SELECT.formatted("orders.id = ?") + "FOR UPDATE OF orders", id);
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

    private Optional<Order> findOne(String sql, Object... parameters) {
        return jdbcTemplate.query(sql, JdbcOrderRepository::toOrder, parameters);
    }

    /** Each row repeats the order and adds one item. */
    private static Optional<Order> toOrder(ResultSet rows) throws SQLException {
        if (!rows.next()) {
            return Optional.empty();
        }
        Double lat = rows.getObject("delivery_lat", Double.class);
        Double lng = rows.getObject("delivery_lng", Double.class);
        Timestamp paidAt = rows.getTimestamp("paid_at");
        List<OrderItem> items = new ArrayList<>();
        Order order = new Order(
                rows.getObject("id", UUID.class),
                rows.getObject("customer_id", UUID.class),
                rows.getObject("restaurant_id", UUID.class),
                rows.getObject("rider_id", UUID.class),
                OrderStatus.valueOf(rows.getString("status")),
                items,
                lat == null ? null : new GeoPoint(lat, lng),
                paidAt == null ? null : paidAt.toInstant(),
                rows.getTimestamp("created_at").toInstant());
        do {
            items.add(new OrderItem(rows.getString("name"), rows.getInt("quantity"), rows.getBigDecimal("price")));
        } while (rows.next());
        return Optional.of(order);
    }
}
