package com.ban.vehicle_management.application.parking.availability;

import com.ban.vehicle_management.domain.parking.zone.model.Zone;
import java.time.Instant;
import java.util.UUID;

public interface ParkingVehicleAdmissionPortIn {
    boolean acceptsNew(Zone zone, UUID vehicleTypeId);
    void requireNew(Zone zone, UUID vehicleTypeId);
    void requireExistingRight(Zone zone, UUID vehicleTypeId, Instant establishedAt);
    boolean stopped(Zone zone, UUID vehicleTypeId);
}
