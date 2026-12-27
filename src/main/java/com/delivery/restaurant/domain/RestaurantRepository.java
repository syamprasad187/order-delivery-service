package com.delivery.restaurant.domain;

import java.util.List;
import java.util.UUID;

public interface RestaurantRepository {

    void insertAll(List<Restaurant> restaurants);

    boolean existsById(UUID id);
}
