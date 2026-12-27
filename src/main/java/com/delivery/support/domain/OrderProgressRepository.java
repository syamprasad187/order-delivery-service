package com.delivery.support.domain;

import java.util.UUID;

public interface OrderProgressRepository {

    OrderProgress find(UUID orderId);
}
