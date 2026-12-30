package com.ban.vehicle_management.entrypoint.dto.parking.zone.request;

public record ZoneVehicleConfigurationRequest(
        Integer configuredCapacity,
        Integer unavailableCapacity,
        Boolean acceptingNew
) {}
