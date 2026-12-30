package com.ban.vehicle_management.entrypoint.dto.parking.zone.request;

import java.util.UUID;

public record UpdateUnavailableCapacityRequest(Integer unavailableCapacity, UUID vehicleTypeId) {
    public UpdateUnavailableCapacityRequest(Integer unavailableCapacity) { this(unavailableCapacity, null); }
}
