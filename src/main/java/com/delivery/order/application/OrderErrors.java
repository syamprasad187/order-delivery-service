package com.delivery.order.application;

import com.delivery.shared.error.ApplicationException;
import com.delivery.shared.error.ErrorCategory;

public final class OrderErrors {

    private OrderErrors() {
    }

    public static ApplicationException orderNotFound() {
        return new ApplicationException(ErrorCategory.NOT_FOUND, "ORDER_NOT_FOUND", "The order does not exist");
    }

    static ApplicationException notYourOrder() {
        return new ApplicationException(ErrorCategory.FORBIDDEN, "FORBIDDEN", "This order belongs to someone else");
    }
}
