package com.ban.vehicle_management.domain.parking.zone.model;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A vehicle type's design limit and admission state; stopped rows retain existing rights. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ZoneVehicleConfiguration {
    private Integer configuredCapacity;
    private Integer unavailableCapacity = 0;
    private Boolean acceptingNew = true;
    private Instant stoppedAt;
}
