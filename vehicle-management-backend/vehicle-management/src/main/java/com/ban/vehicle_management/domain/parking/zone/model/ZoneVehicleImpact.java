package com.ban.vehicle_management.domain.parking.zone.model;

import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class ZoneVehicleImpact {
    private long openSessions;
    private long subscriptionRights;
    private long reservations;
    private long checkInHolds;
    private long renewalHolds;
}
