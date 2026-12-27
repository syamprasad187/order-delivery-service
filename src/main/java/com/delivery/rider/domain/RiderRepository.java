package com.delivery.rider.domain;

import java.util.List;

public interface RiderRepository {

    void insertAll(List<Rider> riders);
}
