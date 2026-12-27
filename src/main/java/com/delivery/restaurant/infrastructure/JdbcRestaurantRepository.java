package com.delivery.restaurant.infrastructure;

import com.delivery.restaurant.domain.Restaurant;
import com.delivery.restaurant.domain.RestaurantRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRestaurantRepository implements RestaurantRepository {

    private final JdbcTemplate jdbcTemplate;

    JdbcRestaurantRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insertAll(List<Restaurant> restaurants) {
        jdbcTemplate.batchUpdate(
                "INSERT INTO restaurants (id, lat, lng) VALUES (?, ?, ?)",
                restaurants.stream()
                        .map(restaurant -> new Object[] {
                                restaurant.id(), restaurant.location().lat(), restaurant.location().lng()})
                        .toList());
    }

    @Override
    public boolean existsById(UUID id) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM restaurants WHERE id = ?)", Boolean.class, id));
    }
}
