package com.ban.vehicle_management.infrastructure.persistence.database.entity.parking;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Entity @Table(name = "subscription_renewal_holds", schema = "parking")
@Getter @Setter
public class SubscriptionRenewalHoldEntity {
    @Id @Column(name = "hold_id") private UUID holdId;
    @Column(name = "renewal_id", nullable = false) private UUID renewalId;
    @Column(name = "zone_id", nullable = false) private UUID zoneId;
    @Column(name = "vehicle_type_id", nullable = false) private UUID vehicleTypeId;
    @Column(name = "parking_space_id") private UUID parkingSpaceId;
    @Column(name = "effective_from", nullable = false) private LocalDate effectiveFrom;
    @Column(name = "effective_to", nullable = false) private LocalDate effectiveTo;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "established_at", nullable = false) private Instant establishedAt;
    @Column(name = "status", nullable = false) private String status;
}
