package com.delivery.dispatch.infrastructure;

import com.delivery.dispatch.domain.DispatchQueue;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** A queue inside PostgreSQL, so adding an order commits together with the status change that caused it. */
@Repository
class JdbcDispatchQueue implements DispatchQueue {

    private final JdbcTemplate jdbcTemplate;

    JdbcDispatchQueue(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void add(UUID orderId) {
        jdbcTemplate.update("INSERT INTO dispatch_queue (order_id, run_at) VALUES (?, clock_timestamp())", orderId);
    }

    /** SKIP LOCKED lets parallel workers take different orders without waiting for each other. */
    @Override
    public Optional<UUID> claimNext(Duration hiddenFor) {
        return jdbcTemplate.queryForList("""
                UPDATE dispatch_queue
                SET run_at = clock_timestamp() + make_interval(secs => ?)
                WHERE order_id = (
                    SELECT order_id FROM dispatch_queue
                    WHERE run_at <= clock_timestamp()
                    ORDER BY run_at
                    LIMIT 1
                    FOR UPDATE SKIP LOCKED)
                RETURNING order_id
                """, UUID.class, hiddenFor.toSeconds()).stream().findFirst();
    }

    @Override
    public void postpone(UUID orderId, Duration delay) {
        jdbcTemplate.update(
                "UPDATE dispatch_queue SET run_at = clock_timestamp() + make_interval(secs => ?) WHERE order_id = ?",
                delay.toSeconds(), orderId);
    }

    @Override
    public void remove(UUID orderId) {
        jdbcTemplate.update("DELETE FROM dispatch_queue WHERE order_id = ?", orderId);
    }
}
