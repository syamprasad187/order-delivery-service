package com.delivery.rider.infrastructure;

import com.delivery.rider.domain.Rider;
import com.delivery.rider.domain.RiderRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRiderRepository implements RiderRepository {

    private final JdbcTemplate jdbcTemplate;

    JdbcRiderRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insertAll(List<Rider> riders) {
        jdbcTemplate.batchUpdate(
                "INSERT INTO riders (id, capacity) VALUES (?, ?)",
                riders.stream()
                        .map(rider -> new Object[] {rider.id(), rider.capacity()})
                        .toList());
    }

    @Override
    public Optional<Rider> findById(UUID id) {
        return jdbcTemplate.query(
                        "SELECT id, capacity, slots_in_use FROM riders WHERE id = ?",
                        (row, rowNumber) -> new Rider(
                                row.getObject("id", UUID.class), row.getInt("capacity"), row.getInt("slots_in_use")),
                        id)
                .stream()
                .findFirst();
    }

    /** The check and the change are one statement, so parallel reservations cannot exceed the capacity. */
    @Override
    public boolean reserveSlot(UUID id) {
        return jdbcTemplate.update(
                "UPDATE riders SET slots_in_use = slots_in_use + 1 WHERE id = ? AND slots_in_use < capacity", id) == 1;
    }

    @Override
    public void releaseSlot(UUID id) {
        jdbcTemplate.update("UPDATE riders SET slots_in_use = slots_in_use - 1 WHERE id = ?", id);
    }
}
