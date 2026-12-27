package com.delivery.order.application;

import com.delivery.shared.error.ApplicationException;
import com.delivery.shared.error.ErrorCategory;

final class OrderErrors {

    private OrderErrors() {
    }

    static ApplicationException orderNotFound() {
        return new ApplicationException(ErrorCategory.NOT_FOUND, "ORDER_NOT_FOUND", "The order does not exist");
    }

    static ApplicationException notYourOrder() {
        return new ApplicationException(ErrorCategory.FORBIDDEN, "FORBIDDEN", "This order belongs to someone else");
    }
}
