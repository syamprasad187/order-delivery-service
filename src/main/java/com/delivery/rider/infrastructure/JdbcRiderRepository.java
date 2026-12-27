package com.delivery.rider.infrastructure;

import com.delivery.rider.domain.Rider;
import com.delivery.rider.domain.RiderRepository;
import java.util.List;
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
}
