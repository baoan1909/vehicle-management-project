package com.ban.vehicle_management.application.parking.capacityallocation.port.out;

import com.ban.vehicle_management.domain.parking.capacityallocation.model.SubscriptionRenewalHold;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface SubscriptionRenewalHoldPortOut {
    SubscriptionRenewalHold save(SubscriptionRenewalHold hold);
    List<SubscriptionRenewalHold> findByRenewalId(UUID renewalId);
    List<SubscriptionRenewalHold> findLiveByZone(UUID zoneId, Instant now);
    boolean overlapsSpace(UUID spaceId, LocalDate from, LocalDate to, Instant now);
}
