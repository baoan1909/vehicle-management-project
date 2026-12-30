package com.ban.vehicle_management.entrypoint.dto.parking.zone.request;

import com.ban.vehicle_management.shared.enumeration.parking.TrackingMode;
import java.util.UUID;
import java.util.Set;
import java.util.Map;

public record CreateZoneRequest(
        UUID parkingLotId,
        UUID parkingLevelId,
        String name,
        UUID vehicleTypeId,
        Set<UUID> vehicleTypeIds,
        Integer capacity,
        TrackingMode trackingMode,
        Map<UUID, ZoneVehicleConfigurationRequest> vehicleTypeConfigurations
) {
    public CreateZoneRequest(UUID parkingLotId, UUID parkingLevelId, String name, UUID vehicleTypeId,
            Set<UUID> vehicleTypeIds, Integer capacity, TrackingMode trackingMode) {
        this(parkingLotId, parkingLevelId, name, vehicleTypeId, vehicleTypeIds, capacity, trackingMode, null);
    }
}
