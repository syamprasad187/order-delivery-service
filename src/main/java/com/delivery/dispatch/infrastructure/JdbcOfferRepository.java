package com.delivery.dispatch.infrastructure;

import com.delivery.dispatch.domain.Offer;
import com.delivery.dispatch.domain.OfferRepository;
import com.delivery.dispatch.domain.OfferStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcOfferRepository implements OfferRepository {

    private static final String SELECT =
            "SELECT id, order_id, rider_id, status, expires_at <= clock_timestamp() AS timed_out FROM offers ";

    private final JdbcTemplate jdbcTemplate;

    JdbcOfferRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insertPending(UUID orderId, UUID riderId, Duration timeout) {
        jdbcTemplate.update("""
                INSERT INTO offers (id, order_id, rider_id, status, expires_at)
                VALUES (?, ?, ?, 'PENDING', clock_timestamp() + make_interval(secs => ?))
                """, UUID.randomUUID(), orderId, riderId, timeout.toSeconds());
    }

    @Override
    public Optional<Offer> findById(UUID id) {
        return find("WHERE id = ?", id).stream().findFirst();
    }

    @Override
    public Optional<Offer> findLive(UUID orderId) {
        return find("WHERE order_id = ? AND status IN ('PENDING', 'ACCEPTED')", orderId).stream().findFirst();
    }

    @Override
    public List<Offer> findOpen(UUID riderId) {
        return find(
                "WHERE rider_id = ? AND status = 'PENDING' AND expires_at > clock_timestamp() ORDER BY created_at",
                riderId);
    }

    @Override
    public void updateStatus(UUID id, OfferStatus status) {
        jdbcTemplate.update("UPDATE offers SET status = ? WHERE id = ?", status.name(), id);
    }

    @Override
    public Optional<UUID> findBestAvailable(UUID orderId, List<UUID> nearbyRiders) {
        return jdbcTemplate.queryForList("""
                SELECT riders.id
                FROM unnest(?::uuid[]) WITH ORDINALITY AS nearby (id, distance_rank)
                JOIN riders ON riders.id = nearby.id
                WHERE riders.slots_in_use < riders.capacity
                ORDER BY (SELECT count(*) FROM offers WHERE offers.order_id = ? AND offers.rider_id = riders.id),
                         nearby.distance_rank
                LIMIT 1
                """, UUID.class, nearbyRiders.toArray(UUID[]::new), orderId).stream().findFirst();
    }

    private List<Offer> find(String condition, UUID parameter) {
        return jdbcTemplate.query(SELECT + condition, JdbcOfferRepository::toOffer, parameter);
    }

    private static Offer toOffer(ResultSet row, int rowNumber) throws SQLException {
        return new Offer(
                row.getObject("id", UUID.class),
                row.getObject("order_id", UUID.class),
                row.getObject("rider_id", UUID.class),
                OfferStatus.valueOf(row.getString("status")),
                row.getBoolean("timed_out"));
    }
}
