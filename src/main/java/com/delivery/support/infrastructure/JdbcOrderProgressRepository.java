package com.delivery.support.infrastructure;

import com.delivery.support.domain.OrderProgress;
import com.delivery.support.domain.OrderProgressRepository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcOrderProgressRepository implements OrderProgressRepository {

    private final JdbcTemplate jdbcTemplate;

    JdbcOrderProgressRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public OrderProgress find(UUID orderId) {
        return jdbcTemplate.queryForObject("""
                SELECT steps.*, search.*
                FROM (SELECT max(changed_at) FILTER (WHERE status = 'ACCEPTED') AS accepted_at,
                             max(changed_at) FILTER (WHERE status = 'READY') AS ready_at,
                             max(changed_at) FILTER (WHERE status = 'PICKED_UP') AS picked_up_at,
                             max(changed_at) FILTER (WHERE status = 'DELIVERED') AS delivered_at
                      FROM order_status_history WHERE order_id = ?) AS steps,
                     (SELECT max(created_at) FILTER (WHERE status = 'ACCEPTED') AS rider_assigned_at,
                             count(*) FILTER (WHERE status = 'PENDING') > 0 AS offer_pending,
                             count(*) FILTER (WHERE status = 'EXPIRED') AS missed_offers
                      FROM offers WHERE order_id = ?) AS search
                """,
                (row, rowNumber) -> new OrderProgress(
                        instant(row, "accepted_at"),
                        instant(row, "ready_at"),
                        instant(row, "rider_assigned_at"),
                        instant(row, "picked_up_at"),
                        instant(row, "delivered_at"),
                        row.getBoolean("offer_pending"),
                        row.getInt("missed_offers")),
                orderId, orderId);
    }

    private static @Nullable Instant instant(ResultSet row, String column) throws SQLException {
        Timestamp value = row.getTimestamp(column);
        return value == null ? null : value.toInstant();
    }
}
