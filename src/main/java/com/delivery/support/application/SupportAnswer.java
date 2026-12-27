package com.delivery.support.application;

import org.jspecify.annotations.Nullable;

/** The report always comes from the database, whoever worded the answer. */
public record SupportAnswer(String answer, boolean writtenByAi, @Nullable OrderReport report) {
}
