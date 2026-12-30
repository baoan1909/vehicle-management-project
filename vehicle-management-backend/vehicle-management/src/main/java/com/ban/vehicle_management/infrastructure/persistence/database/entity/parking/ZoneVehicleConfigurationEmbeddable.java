package com.ban.vehicle_management.infrastructure.persistence.database.entity.parking;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
public class ZoneVehicleConfigurationEmbeddable {
    @Column(name = "configured_capacity")
    private Integer configuredCapacity;
    @Column(name = "unavailable_capacity", nullable = false)
    private Integer unavailableCapacity = 0;
    @Column(name = "accepting_new", nullable = false)
    private Boolean acceptingNew = true;
    @Column(name = "stopped_at")
    private Instant stoppedAt;
}
