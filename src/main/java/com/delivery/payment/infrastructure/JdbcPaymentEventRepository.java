package com.delivery.payment.infrastructure;

import com.delivery.payment.domain.PaymentEvent;
import com.delivery.payment.domain.PaymentEventRepository;
import java.sql.Timestamp;
import java.time.Instant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcPaymentEventRepository implements PaymentEventRepository {

    private final JdbcTemplate jdbcTemplate;

    JdbcPaymentEventRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean insertIfNew(PaymentEvent event, Instant receivedAt) {
        return jdbcTemplate.update("""
                INSERT INTO payment_events (id, order_id, amount, received_at)
                VALUES (?, ?, ?, ?)
                ON CONFLICT (id) DO NOTHING
                """, event.id(), event.orderId(), event.amount(), Timestamp.from(receivedAt)) == 1;
    }
}
