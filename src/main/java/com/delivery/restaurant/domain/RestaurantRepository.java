package com.delivery.restaurant.domain;

import java.util.List;

public interface RestaurantRepository {

    void insertAll(List<Restaurant> restaurants);
}
