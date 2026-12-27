package com.delivery.order.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** The price is for one unit. */
public record OrderItem(String name, int quantity, BigDecimal price) {

    /** A fixed scale makes equal prices such as 99.5 and 99.50 compare as equal. */
    public OrderItem {
        price = price.setScale(2, RoundingMode.UNNECESSARY);
    }

    BigDecimal total() {
        return price.multiply(BigDecimal.valueOf(quantity));
    }
}
