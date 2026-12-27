package com.delivery.shared.error;

import java.util.Locale;

/** Converts Java property names to the names used in the JSON API. */
final class SnakeCase {

    private SnakeCase() {
    }

    static String of(String propertyPath) {
        return propertyPath.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
    }
}
