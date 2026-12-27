package com.delivery.support.application;

import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Words an answer to a question, using only what the lookup returns. */
public interface SupportAssistant {

    /** Returns nothing when no assistant is available, so the caller can answer without one. */
    Optional<String> answer(String question, @Nullable UUID orderId, OrderLookup lookup);
}
