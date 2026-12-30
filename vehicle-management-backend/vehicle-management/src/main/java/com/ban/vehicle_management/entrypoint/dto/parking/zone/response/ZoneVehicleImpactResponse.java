package com.ban.vehicle_management.entrypoint.dto.parking.zone.response;

import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class ZoneVehicleImpactResponse {
    private long openSessions;
    private long subscriptionRights;
    private long reservations;
    private long checkInHolds;
    private long renewalHolds;
}
