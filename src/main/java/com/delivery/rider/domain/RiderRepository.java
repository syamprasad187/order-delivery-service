package com.delivery.rider.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RiderRepository {

    void insertAll(List<Rider> riders);

    Optional<Rider> findById(UUID id);

    /** Returns false when the rider is already at capacity. */
    boolean reserveSlot(UUID id);

    void releaseSlot(UUID id);
}
