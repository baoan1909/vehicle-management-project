package com.ban.vehicle_management.domain.parking.capacityallocation.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class SubscriptionRenewalHold {
    private UUID holdId;
    private UUID renewalId;
    private UUID zoneId;
    private UUID vehicleTypeId;
    private UUID parkingSpaceId;
    private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
    private Instant expiresAt;
    private Instant establishedAt;
    private String status;
}
