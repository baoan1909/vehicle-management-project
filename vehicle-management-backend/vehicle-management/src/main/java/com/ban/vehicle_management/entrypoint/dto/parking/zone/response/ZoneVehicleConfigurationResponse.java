package com.ban.vehicle_management.entrypoint.dto.parking.zone.response;

import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ZoneVehicleConfigurationResponse {
    private Integer configuredCapacity;
    private Integer unavailableCapacity;
    private Boolean acceptingNew;
    private Instant stoppedAt;
}
