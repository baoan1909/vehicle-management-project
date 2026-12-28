package com.ban.vehicle_management.application.parking.customerreservation.port.in;

import com.ban.vehicle_management.application.parking.customerreservation.model.ParkingPlateLookupResult;
import java.util.UUID;

public interface ParkingPlateLookupPortIn {
    ParkingPlateLookupResult lookup(UUID parkingLotId, String licensePlate);
}
